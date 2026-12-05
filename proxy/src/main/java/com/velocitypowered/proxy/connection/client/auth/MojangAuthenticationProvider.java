package com.velocitypowered.proxy.connection.client.auth;

/**
 * Authenticates players against the official Mojang session server.
 */
public class MojangAuthenticationProvider extends AbstractHttpAuthenticationProvider {

  public static final String DEFAULT_SESSION_SERVER_URL =
          "https://sessionserver.mojang.com/session/minecraft/hasJoined";

  public MojangAuthenticationProvider(String userAgent) {
    super(DEFAULT_SESSION_SERVER_URL, userAgent);
  }

  public MojangAuthenticationProvider(String sessionServerUrl, String userAgent) {
    super(sessionServerUrl, userAgent);
  }

  @Override
  public String name() {
    return "Mojang";
  }
}