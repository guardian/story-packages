package story_packages.services

import java.nio.charset.StandardCharsets.UTF_8

import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers
import play.api.libs.json.{JsNull, Json}

class OpenGraphTest extends AnyFlatSpec with Matchers {
  private def parse(html: String, url: String = "https://www.example.com/page"): OpenGraphData =
    OpenGraph.parse(html.getBytes(UTF_8), OpenGraph.validateUrl(url))

  "Open Graph parsing" should "extract only supported fields as text" in {
    val data = parse(
      """<title>Fallback</title>
        |<meta property="og:title" content="&lt;strong&gt;Headline&lt;/strong&gt;">
        |<meta property="og:description" content="Tea &amp; cake">
        |<meta property="og:site_name" content="Site">
        |<meta property="og:extra" content="Other"><body><p>Page content</p></body>""".stripMargin
    )
    data should be(OpenGraphData(Some("<strong>Headline</strong>"), Some("Tea & cake"), Some("Site")))
    Json.toJson(data) should be(Json.obj(
      "title" -> "<strong>Headline</strong>", "description" -> "Tea & cake", "siteName" -> "Site"
    ))
  }

  it should "use the title and host fallbacks" in {
    val data = parse("<title>Fallback &amp; title</title>")
    data should be(OpenGraphData(Some("Fallback & title"), None, Some("example.com")))
    (Json.toJson(data) \ "description").get should be(JsNull)
  }

  it should "omit the site name for Guardian URLs" in {
    val data = parse("""<meta property="og:site_name" content="Guardian">""", "https://theguardian.com/")
    data.siteName should be(None)
    (Json.toJson(data) \ "siteName").get should be(JsNull)
  }

  "Destination validation" should "reject malformed, non-HTTP and credential-bearing URLs" in {
    Seq("file:///etc/passwd", "ftp://example.com/", "http://user@example.com/", "http://", "http://example.com:99999/")
      .foreach(value => intercept[OpenGraph.InvalidDestination](OpenGraph.validateUrl(value)))
    OpenGraph.validateUrl("https://example.com/path#fragment").toString should be("https://example.com/path")
    OpenGraph.validateUrl("HTTP://localhost:65535/").getHost should be("localhost")
  }
}
