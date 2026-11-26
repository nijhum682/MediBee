package com.medibee.webapp;
import com.medibee.webapp.auth.AuthenticatedUser;
import java.time.Duration;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.client.RestClient;
import org.springframework.http.client.JdkClientHttpRequestFactory;
@Controller
public class PageController {
 private final RestClient client;
 public PageController(@Value("${medibee.gateway-url}") String url) {
  var factory=new JdkClientHttpRequestFactory(java.net.http.HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build());
  factory.setReadTimeout(Duration.ofSeconds(3)); client=RestClient.builder().baseUrl(url).requestFactory(factory).build();
 }
 @GetMapping("/") String home(){ return "public/home"; }
 @GetMapping("/about") String about(){ return "public/about"; }
 @GetMapping("/login") String login(
         @RequestParam(value = "error", required = false) String error,
         @RequestParam(value = "logout", required = false) String logout,
         Authentication authentication,
         Model model){
  if (authentication != null
          && authentication.isAuthenticated()
          && !(authentication instanceof AnonymousAuthenticationToken)
          && authentication.getPrincipal() instanceof AuthenticatedUser user) {
   return "redirect:" + user.dashboardPath();
  }
  if (error != null) {
   String message = switch (error) {
    case "pending" -> "Your staff account is pending administrator approval.";
    case "suspended" -> "Your account has been suspended. Please contact an administrator.";
    case "rejected" -> "Your registration request was rejected.";
    case "unavailable" -> "Sign-in service is currently unavailable. Please try again.";
    case "blocked" -> "Your account is not active and cannot sign in.";
    default -> "Invalid email or password.";
   };
   model.addAttribute("loginError", message);
  }
  if (logout != null) {
   model.addAttribute("logoutNotice", "You have been signed out securely.");
  }
  return "auth/login";
 }
 @GetMapping("/register") String register(){ return "auth/register"; }
 @GetMapping("/doctors") String doctors(){ return "public/doctors"; }
 @GetMapping("/system") String system(Model model){
  var services=new LinkedHashMap<String,String>();
  for(String name:List.of("identity","appointments","medical")) {
   try { var result=client.get().uri("/api/v1/"+name+"/status").retrieve().body(Map.class); services.put(name,result!=null&&"UP".equals(result.get("status"))?"UP":"DOWN"); }
   catch(Exception e){ services.put(name,"UNAVAILABLE"); }
  }
  model.addAttribute("services",services); return "public/system";
 }
}
