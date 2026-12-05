package com.velocitypowered.proxy.connection.client.auth;

import com.google.common.net.UrlEscapers;
import com.google.gson.JsonParseException;
import com.velocitypowered.api.util.GameProfile;
import com.velocitypowered.proxy.VelocityServer;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.checkerframework.checker.nullness.qual.Nullable;

public abstract class AbstractHttpAuthenticationProvider implements AuthenticationProvider {

  private static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(10);

  private final Logger logger = LogManager.getLogger(getClass());
  private final String sessionServerUrl;
  private final String userAgent;
  private final Duration timeout;

  protected AbstractHttpAuthenticationProvider(String sessionServerUrl, String userAgent) {
    this(sessionServerUrl, userAgent, DEFAULT_TIMEOUT);
  }

  protected AbstractHttpAuthenticationProvider(
          String sessionServerUrl,
          String userAgent,
          Duration timeout) {
    this.sessionServerUrl = Objects.requireNonNull(sessionServerUrl, "sessionServerUrl");
    this.userAgent = Objects.requireNonNull(userAgent, "userAgent");
    this.timeout = Objects.requireNonNull(timeout, "timeout");
  }

  @Override
  public CompletableFuture<AuthenticationResult> authenticate(
          HttpClient httpClient,
          String username,
          String serverId,
          @Nullable String playerIp) {
    final HttpRequest request;
    try {
      String url = buildRequestUrl(username, serverId, playerIp);
      request = HttpRequest.newBuilder()
              .uri(URI.create(url))
              .header("User-Agent", userAgent)
              .timeout(timeout)
              .GET()
              .build();
    } catch (IllegalArgumentException e) {
      logger.error("Invalid {} session server URL: {}", name(), sessionServerUrl, e);
      return CompletableFuture.completedFuture(AuthenticationResult.Failure.error(e));
    }

    return httpClient.sendAsync(request, HttpResponse.BodyHandlers.ofString())
            .handle((response, throwable) -> handleResponse(username, response, throwable));
  }

  protected String buildRequestUrl(
          String username,
          String serverId,
          @Nullable String playerIp) {
    var escaper = UrlEscapers.urlFormParameterEscaper();
    String separator = sessionServerUrl.contains("?") ? "&" : "?";

    StringBuilder url = new StringBuilder(sessionServerUrl.length() + 128)
            .append(sessionServerUrl)
            .append(separator)
            .append("username=").append(escaper.escape(username))
            .append("&serverId=").append(escaper.escape(serverId));

    if (playerIp != null) {
      url.append("&ip=").append(escaper.escape(playerIp));
    }

    return url.toString();
  }

  private AuthenticationResult handleResponse(
          String username,
          @Nullable HttpResponse<String> response,
          @Nullable Throwable throwable) {
    if (throwable != null) {
      Throwable cause = (throwable instanceof CompletionException && throwable.getCause() != null)
              ? throwable.getCause()
              : throwable;
      return AuthenticationResult.Failure.error(cause);
    }

    if (response == null) {
      return new AuthenticationResult.Failure(null, null);
    }

    int statusCode = response.statusCode();

    if (statusCode == 200) {
      try {
        GameProfile profile = VelocityServer.GENERAL_GSON.fromJson(
                response.body(), GameProfile.class);

        if (profile == null || profile.getId() == null) {
          logger.error(
                  "{} returned HTTP 200 with invalid profile for user {}: {}",
                  name(), username, response.body());
          return AuthenticationResult.Failure.status(statusCode);
        }

        return new AuthenticationResult.Success(profile);
      } catch (JsonParseException e) {
        logger.error("Failed to parse {} session response for user {}", name(), username, e);
        return new AuthenticationResult.Failure(statusCode, e);
      }
    }

    if (statusCode == 204) {
      return AuthenticationResult.NotFound.INSTANCE;
    }

    logger.error(
            "Unexpected status code {} from {} session server for user {}",
            statusCode, name(), username);
    return AuthenticationResult.Failure.status(statusCode);
  }
}