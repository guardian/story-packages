package story_packages.services

import java.io.{ByteArrayInputStream, IOException}
import java.net.URI
import java.nio.charset.{Charset, IllegalCharsetNameException}
import java.util.Locale

import org.apache.pekko.stream.Materializer
import org.apache.pekko.stream.scaladsl.Sink
import org.apache.pekko.util.ByteString
import org.jsoup.Jsoup
import play.api.Logger
import play.api.http.MediaType
import play.api.libs.json.{Json, OWrites}
import play.api.libs.ws.WSClient

import scala.concurrent.{ExecutionContext, Future}
import scala.concurrent.duration._
import scala.jdk.CollectionConverters._
import scala.util.Try

case class OpenGraphData(title: Option[String], description: Option[String], siteName: Option[String])

object OpenGraphData {
  implicit val writes: OWrites[OpenGraphData] = OWrites { data =>
    Json.obj("title" -> data.title, "description" -> data.description, "siteName" -> data.siteName)
  }
}

object OpenGraph {
  private val maxRedirects = 5
  private val maxBytes = 8 * 1024 * 1024
  private val redirectStatuses = Set(301, 302, 303, 307, 308)
  private val logger = Logger(getClass)

  class InvalidDestination(message: String) extends IOException(message)

  private def isValidHttpUrl(uri: URI): Boolean = {
    val scheme = Option(uri.getScheme).map(_.toLowerCase(Locale.ROOT))
    scheme.exists(s => s == "http" || s == "https") &&
      uri.getHost != null && uri.getRawUserInfo == null &&
      uri.getPort <= 65535
  }

  def validateUrl(value: String): URI = {
    val uri = try new URI(value.takeWhile(_ != '#'))
    catch {
      case _: java.net.URISyntaxException => throw new InvalidDestination("Invalid URL")
    }
    if (!isValidHttpUrl(uri)) throw new InvalidDestination("Invalid URL")
    uri
  }

  private def isGuardian(uri: URI): Boolean = {
    val host = uri.getHost.toLowerCase(Locale.ROOT)
    host == "theguardian.com" || host == "www.theguardian.com"
  }

  private def isRedirect(status: Int): Boolean = redirectStatuses.contains(status)

  private def isSuccessful(status: Int): Boolean = status >= 200 && status < 300

  private def charset(contentType: Option[String]): Option[String] = {
    val declared = contentType.flatMap(MediaType.parse.apply).flatMap(_.parameters.collectFirst {
      case (name, Some(value)) if name.equalsIgnoreCase("charset") => value
    })
    declared.flatMap { value =>
      try {
        if (Charset.isSupported(value)) Some(value)
        else {
          logger.warn(s"Unsupported Open Graph response charset: $value")
          None
        }
      } catch {
        case _: IllegalCharsetNameException =>
          logger.warn(s"Invalid Open Graph response charset: $value")
          None
      }
    }
  }

  def parse(bytes: Array[Byte], url: URI, contentType: Option[String] = None): OpenGraphData = {
    val doc = Jsoup.parse(new ByteArrayInputStream(bytes), charset(contentType).orNull, url.toString)
    val graph = doc.select("meta[property^=og:]").asScala.map { tag =>
      tag.attr("property") -> Option(tag.attr("content")).filter(_.nonEmpty)
    }.toMap
    def field(name: String): Option[String] = graph.get(name).flatten
    val host = url.getHost.toLowerCase(Locale.ROOT)
    OpenGraphData(
      field("og:title").orElse(Option(doc.title().trim).filter(_.nonEmpty)),
      field("og:description"),
      if (isGuardian(url)) None else field("og:site_name").orElse(Some(host.stripPrefix("www.")))
    )
  }

  def fetch(value: String, ws: WSClient)(implicit ec: ExecutionContext, materializer: Materializer): Future[OpenGraphData] = {
    val deadline = 15.seconds.fromNow
    Future.fromTry(Try(validateUrl(value))).flatMap { original =>
      val initial = if (isGuardian(original)) {
        val separator = if (original.getRawQuery == null) "?" else "&"
        validateUrl(original.toString + separator + "view=mobile")
      } else original

      def request(current: URI, redirects: Int): Future[OpenGraphData] = {
        val remaining = deadline.timeLeft
        if (remaining <= Duration.Zero) Future.failed(new IOException("Upstream request timed out"))
        else ws.url(current.toString)
          .withFollowRedirects(false)
          .withRequestTimeout(remaining)
          .stream()
          .flatMap { response =>
            val status = response.status
            if (isRedirect(status)) {
              response.bodyAsSource.runWith(Sink.cancelled)
              Future.fromTry(Try {
                if (redirects >= maxRedirects) throw new IOException("Too many redirects")
                val location = response.header("Location").getOrElse(throw new IOException("Redirect missing location"))
                try validateUrl(current.resolve(location).toString)
                catch {
                  case _: IllegalArgumentException => throw new IOException("Invalid redirect")
                }
              }).flatMap(request(_, redirects + 1))
            } else if (isSuccessful(status)) {
              response.bodyAsSource
                .idleTimeout(5.seconds)
                .completionTimeout(deadline.timeLeft.max(1.nanosecond))
                .runFold(ByteString.empty) { (body, chunk) =>
                  if (chunk.length > maxBytes - body.length) throw new IOException("Upstream response too large")
                  body ++ chunk
                }
                .map(body => parse(body.toArray, original, response.header("Content-Type")))
            } else {
              response.bodyAsSource.runWith(Sink.cancelled)
              Future.failed(new IOException(s"Upstream returned HTTP $status"))
            }
          }
      }
      request(initial, 0)
    }
  }
}
