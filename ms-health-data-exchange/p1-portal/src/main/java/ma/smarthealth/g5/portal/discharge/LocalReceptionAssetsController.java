package ma.smarthealth.g5.portal.discharge;

import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

/** Serves only the existing public P4 assets through the portal in local mode. */
@RestController
@Profile("local & !mysql & !prod & !production")
public class LocalReceptionAssetsController {
    private final RestClient client;
    public LocalReceptionAssetsController(@Value("${app.discharge.base-url:http://localhost:8014}") String baseUrl) {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(5));
        factory.setReadTimeout(Duration.ofSeconds(10));
        this.client = RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
    }
    @GetMapping(value="/local-reception/{asset}")
    public org.springframework.http.ResponseEntity<String> asset(@PathVariable String asset) {
        if (!java.util.Set.of("index.html", "styles.css", "app.js").contains(asset))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        String content = client.get().uri("/" + asset).retrieve().body(String.class);
        if ("index.html".equals(asset)) {
            content = content.replace("href=\"/styles.css\"", "href=\"/local-reception/styles.css\"")
                .replace("src=\"/app.js\"", "src=\"/local-reception/app.js\"")
                .replace("</head>", "<style>.sidebar,.topbar{display:none!important}.workspace{width:100%;margin:0!important}.app-shell{min-height:0}</style></head>");
        }
        MediaType type = "index.html".equals(asset) ? MediaType.TEXT_HTML :
                "styles.css".equals(asset) ? MediaType.valueOf("text/css") : MediaType.valueOf("application/javascript");
        return org.springframework.http.ResponseEntity.ok().contentType(type).cacheControl(org.springframework.http.CacheControl.noStore()).body(content);
    }
}
