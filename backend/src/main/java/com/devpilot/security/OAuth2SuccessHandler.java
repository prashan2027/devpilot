package com.devpilot.security;

import com.devpilot.domain.User;
import com.devpilot.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class OAuth2SuccessHandler implements AuthenticationSuccessHandler {

    private final OAuth2AuthorizedClientService authorizedClientService;
    private final UserRepository userRepository;
    private final TokenEncryptionService tokenEncryptionService;
    private final JwtService jwtService;

    @Value("${devpilot.frontend-url}")
    private String frontendUrl;

    @Override
    public void onAuthenticationSuccess(
            HttpServletRequest request,
            HttpServletResponse response,
            Authentication authentication
    ) throws IOException {
        OAuth2AuthenticationToken oauthToken = (OAuth2AuthenticationToken) authentication;
        OAuth2User principal = oauthToken.getPrincipal();
        Map<String, Object> attrs = principal.getAttributes();

        Long githubId = ((Number) attrs.get("id")).longValue();
        String username = String.valueOf(attrs.get("login"));
        String email = attrs.get("email") != null ? String.valueOf(attrs.get("email")) : null;
        String avatarUrl = attrs.get("avatar_url") != null ? String.valueOf(attrs.get("avatar_url")) : null;

        OAuth2AuthorizedClient client = authorizedClientService.loadAuthorizedClient(
                oauthToken.getAuthorizedClientRegistrationId(),
                oauthToken.getName()
        );
        String accessToken = client != null && client.getAccessToken() != null
                ? client.getAccessToken().getTokenValue()
                : "";

        User user = userRepository.findByGithubId(githubId).orElseGet(User::new);
        user.setGithubId(githubId);
        user.setUsername(username);
        user.setEmail(email);
        user.setAvatarUrl(avatarUrl);
        user.setEncryptedAccessToken(tokenEncryptionService.encrypt(accessToken));
        user = userRepository.save(user);

        String jwt = jwtService.generateToken(user.getId(), user.getUsername());
        boolean isHttps = frontendUrl.startsWith("https://");
        ResponseCookie cookie = ResponseCookie.from(JwtAuthFilter.AUTH_COOKIE_NAME, jwt)
                .httpOnly(true)
                .secure(isHttps)
                .sameSite(isHttps ? "None" : "Lax")
                .path("/")
                .maxAge(7 * 24 * 60 * 60)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());

        response.sendRedirect(frontendUrl + "/dashboard");
    }
}
