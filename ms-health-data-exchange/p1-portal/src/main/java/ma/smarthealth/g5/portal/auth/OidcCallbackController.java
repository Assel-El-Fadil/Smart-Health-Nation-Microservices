package ma.smarthealth.g5.portal.auth;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class OidcCallbackController {
    @GetMapping("/oauth2/callback")
    public String callback() {
        return "forward:/index.html";
    }
}
