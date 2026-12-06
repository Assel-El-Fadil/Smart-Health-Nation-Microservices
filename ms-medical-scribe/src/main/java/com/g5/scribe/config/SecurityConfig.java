package com.g5.scribe.config;
import org.springframework.context.annotation.*;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.www.BasicAuthenticationFilter;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.core.env.Environment;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.util.List;
@Configuration
public class SecurityConfig {
 @Bean SecurityFilterChain security(HttpSecurity http,Environment env) throws Exception {
  boolean local=env.acceptsProfiles(org.springframework.core.env.Profiles.of("local"));
  if(local && env.acceptsProfiles(org.springframework.core.env.Profiles.of("prod","production")))
   throw new IllegalStateException("Profil local interdit avec production");
  http.csrf(c->c.disable()).sessionManagement(s->s.sessionCreationPolicy(org.springframework.security.config.http.SessionCreationPolicy.STATELESS));
  http.authorizeHttpRequests(a->a.anyRequest().hasRole("DOCTOR"));
  http.exceptionHandling(e->e.authenticationEntryPoint((r,s,x)->{s.setStatus(401);s.setContentType("application/problem+json");s.getWriter().write("{\"status\":401,\"detail\":\"Authentification medicale requise\"}");})
   .accessDeniedHandler((r,s,x)->{s.setStatus(403);s.setContentType("application/problem+json");s.getWriter().write("{\"status\":403,\"detail\":\"Acces reserve au medecin\"}");}));
  if(local) http.addFilterBefore(new OncePerRequestFilter() {
   protected void doFilterInternal(HttpServletRequest req,HttpServletResponse res,FilterChain chain) throws ServletException,IOException {
    // No user-supplied identity headers. Loopback binding is enforced by application-local.yml.
        String origin=req.getHeader("Origin");
    if(origin!=null&&!origin.equals("http://127.0.0.1:5173")&&!origin.equals("http://localhost:5173")&&!origin.equals("http://127.0.0.1:8015")) {res.setStatus(403);return;}
    var context=SecurityContextHolder.createEmptyContext();
    context.setAuthentication(new UsernamePasswordAuthenticationToken("INPE-DEMO-G5",null,List.of(new SimpleGrantedAuthority("ROLE_DOCTOR"))));
    SecurityContextHolder.setContext(context);
    try {chain.doFilter(req,res);} finally {SecurityContextHolder.clearContext();}
   }
  },BasicAuthenticationFilter.class);
  return http.build();
 }
}