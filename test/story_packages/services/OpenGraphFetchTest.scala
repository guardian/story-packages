package story_packages.services

import java.io.IOException
import java.net.InetSocketAddress
import java.nio.charset.StandardCharsets.{ISO_8859_1, UTF_8}

import com.sun.net.httpserver.{HttpExchange, HttpServer}
import org.apache.pekko.actor.ActorSystem
import org.apache.pekko.stream.Materializer
import org.scalatest.BeforeAndAfterAll
import org.scalatest.concurrent.ScalaFutures
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers
import org.scalatest.time.{Seconds, Span}
import play.api.libs.ws.ahc.AhcWSClient

import scala.concurrent.ExecutionContext

class OpenGraphFetchTest extends AnyFlatSpec with Matchers with ScalaFutures with BeforeAndAfterAll {
  implicit private val system: ActorSystem = ActorSystem("open-graph-test")
  implicit private val materializer: Materializer = Materializer(system)
  implicit private val ec: ExecutionContext = system.dispatcher
  implicit override val patienceConfig: PatienceConfig = PatienceConfig(timeout = Span(10, Seconds))

  private val client = AhcWSClient()
  private val server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0)
  server.createContext("/", (exchange: HttpExchange) => {
    val (status, body) = exchange.getRequestURI.getPath match {
      case "/redirect" =>
        exchange.getResponseHeaders.add("Location", "/page")
        (302, Array.emptyByteArray)
      case "/loop" =>
        exchange.getResponseHeaders.add("Location", "/loop")
        (302, Array.emptyByteArray)
      case "/invalid-redirect" =>
        exchange.getResponseHeaders.add("Location", "file:///etc/passwd")
        (302, Array.emptyByteArray)
      case "/charset" =>
        exchange.getResponseHeaders.add("Content-Type", "text/html; Charset=\"ISO-8859-1\"")
        (200, """<meta charset="UTF-8"><title>Café</title><meta property="og:description" content="Crème">""".getBytes(ISO_8859_1))
      case "/invalid-charset" =>
        exchange.getResponseHeaders.add("Content-Type", "text/html; charset=not-a-charset")
        (200, """<meta charset="UTF-8"><title>Café</title>""".getBytes(UTF_8))
      case "/html-charset" =>
        (200, """<meta charset="ISO-8859-1"><title>Café</title>""".getBytes(ISO_8859_1))
      case "/large" => (200, Array.fill[Byte](8 * 1024 * 1024 + 1)(65))
      case "/missing" => (404, Array.emptyByteArray)
      case _ => (200, """<title>Fallback</title><meta property="og:title" content="Title">""".getBytes(UTF_8))
    }
    exchange.sendResponseHeaders(status, body.length.toLong)
    if (body.nonEmpty) exchange.getResponseBody.write(body)
    exchange.close()
  })
  server.start()
  private val base = s"http://127.0.0.1:${server.getAddress.getPort}"

  override protected def afterAll(): Unit = {
    try {
      server.stop(0)
      client.close()
      system.terminate().futureValue
    } finally super.afterAll()
  }

  "Open Graph fetching" should "follow relative redirects and parse the response" in {
    OpenGraph.fetch(base + "/redirect", client).futureValue should be(
      OpenGraphData(Some("Title"), None, Some("127.0.0.1"))
    )
  }

  it should "reject invalid redirect destinations and redirect loops" in {
    OpenGraph.fetch(base + "/invalid-redirect", client).failed.futureValue shouldBe a[OpenGraph.InvalidDestination]
    OpenGraph.fetch(base + "/loop", client).failed.futureValue shouldBe a[IOException]
  }

  it should "honor the HTTP response charset" in {
    OpenGraph.fetch(base + "/charset", client).futureValue should be(
      OpenGraphData(Some("Café"), Some("Crème"), Some("127.0.0.1"))
    )
  }

  it should "detect HTML charsets when the HTTP charset is missing or unsupported" in {
    Seq("/html-charset", "/invalid-charset").foreach { path =>
      OpenGraph.fetch(base + path, client).futureValue.title should be(Some("Café"))
    }
  }

  it should "reject unsuccessful and oversized responses" in {
    OpenGraph.fetch(base + "/missing", client).failed.futureValue shouldBe a[IOException]
    OpenGraph.fetch(base + "/large", client).failed.futureValue shouldBe a[IOException]
  }
}
