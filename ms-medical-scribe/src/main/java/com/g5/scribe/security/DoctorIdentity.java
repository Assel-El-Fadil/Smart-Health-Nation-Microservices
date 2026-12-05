package com.g5.scribe.security;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;
@Component
public class DoctorIdentity {
 // G1 adapter must map a VERIFIED token to this internal authority and stable INPE principal.
 public String requireDoctor() {
  var a=SecurityContextHolder.getContext().getAuthentication();
  if(a==null || !a.isAuthenticated() || a.getAuthorities().stream().noneMatch(r->r.getAuthority().equals("ROLE_DOCTOR")))
   throw new AccessDeniedException("Acces reserve au medecin");
  return a.getName();
 }
}