import java.net.URI;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
public class GroqConnectionCheck {
 public static void main(String[] args){
  String key=System.getenv("GROQ_API_KEY");String base=System.getenv("GROQ_BASE_URL");if(base==null||base.isBlank())base="https://api.groq.com/openai/v1";
  if(key==null||key.isBlank()){System.out.println("JAVA_KEY_MISSING");System.exit(3);}
  try{
   var uri=URI.create(base);if(!"https".equals(uri.getScheme())||!"api.groq.com".equals(uri.getHost())||uri.getUserInfo()!=null||uri.getQuery()!=null){System.out.println("JAVA_BASE_URL_UNEXPECTED: l URL de configuration differe du service Groq officiel");System.exit(4);}
   var f=new SimpleClientHttpRequestFactory();f.setConnectTimeout(10000);f.setReadTimeout(15000);
   var client=RestClient.builder().baseUrl(base).requestFactory(f).defaultHeader(HttpHeaders.AUTHORIZATION,"Bearer "+key).build();
   int status=client.get().uri("/models").exchange((request,response)->{System.out.println("JAVA_PATH="+request.getURI().getPath());return response.getStatusCode().value();});
   System.out.println("JAVA_HTTP="+status);if(status!=200)System.exit(2);
  }catch(Exception e){System.out.println("JAVA_NETWORK_ERROR: connexion Java impossible, sans detail sensible");System.exit(5);}
 }
}