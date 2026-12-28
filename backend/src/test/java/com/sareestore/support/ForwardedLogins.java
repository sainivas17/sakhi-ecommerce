package com.sareestore.support;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse.BodyHandlers;

/** Failing logins over a real connection from 127.0.0.1, with a chosen {@code X-Forwarded-For}. */
public final class ForwardedLogins {

  private static final String BODY =
      "{\"email\":\"nobody@example.com\",\"password\":\"wrong-password\"}";

  private final URI uri;

  public ForwardedLogins(int port) {
    this.uri = URI.create("http://127.0.0.1:" + port + "/api/v1/admin/auth/login");
  }

  /** Returns the response status. */
  public int attempt(String forwardedFor) throws IOException, InterruptedException {
    HttpRequest request =
        HttpRequest.newBuilder(uri)
            .header("Content-Type", "application/json")
            .header("X-Forwarded-For", forwardedFor)
            .POST(BodyPublishers.ofString(BODY))
            .build();
    try (HttpClient client = HttpClient.newHttpClient()) {
      return client.send(request, BodyHandlers.discarding()).statusCode();
    }
  }

  /** Uses up the five attempts allowed for one address and email. */
  public void exhaust(String forwardedFor) throws IOException, InterruptedException {
    for (int attempt = 0; attempt < 5; attempt++) {
      attempt(forwardedFor);
    }
  }
}
