package com.g1.msidentiteins.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.AbstractAuthenticationProcessingFilter;
import org.springframework.security.web.authentication.SavedRequestAwareAuthenticationSuccessHandler;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationFailureHandler;
import org.springframework.security.web.authentication.session.ChangeSessionIdAuthenticationStrategy;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;

/**
 * {@code POST /login/otp} with {@code code}: second step of the CIN login. The CIN comes from the
 * session (stored by the login page at step one, never from this request). Like form login: on
 * success the session id changes, the authentication is saved in the session and the browser goes
 * back to the saved {@code /oauth2/authorize} request; on failure to {@code /login/otp?error}.
 */
public class OtpAuthenticationFilter extends AbstractAuthenticationProcessingFilter {

    /** Session attribute holding the CIN being logged in (set by the login page controller). */
    public static final String SESSION_CIN = OtpAuthenticationFilter.class.getName() + ".CIN";

    public OtpAuthenticationFilter(AuthenticationManager authenticationManager) {
        super(PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/login/otp"), authenticationManager);
        setSecurityContextRepository(new HttpSessionSecurityContextRepository());
        setSessionAuthenticationStrategy(new ChangeSessionIdAuthenticationStrategy());
        setAuthenticationSuccessHandler(new SavedRequestAwareAuthenticationSuccessHandler());
        setAuthenticationFailureHandler(new SimpleUrlAuthenticationFailureHandler("/login/otp?error"));
    }

    @Override
    public Authentication attemptAuthentication(HttpServletRequest request, HttpServletResponse response) {
        HttpSession session = request.getSession(false);
        Object cin = session == null ? null : session.getAttribute(SESSION_CIN);
        OtpAuthenticationToken attempt = new OtpAuthenticationToken(
                cin instanceof String value ? value : null, request.getParameter("code"));
        attempt.setDetails(authenticationDetailsSource.buildDetails(request));
        Authentication result = getAuthenticationManager().authenticate(attempt);
        if (session != null) {
            session.removeAttribute(SESSION_CIN);
        }
        return result;
    }
}
