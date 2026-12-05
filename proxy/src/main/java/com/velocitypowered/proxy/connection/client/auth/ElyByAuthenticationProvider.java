package com.velocitypowered.proxy.connection.client.auth;

/**
 * Authenticates players against the Ely.by session server.
 */
public class ElyByAuthenticationProvider extends AbstractHttpAuthenticationProvider {

  public ElyByAuthenticationProvider(String sessionServerUrl, String userAgent) {
    super(sessionServerUrl, userAgent);
  }

  @Override
  public String name() {
    return "ElyBy";
  }
}