package com.example.api;

import akka.http.javadsl.model.HttpRequest;
import akka.http.javadsl.model.HttpResponse;
import akka.javasdk.annotations.Acl;
import akka.javasdk.annotations.http.Get;
import akka.javasdk.annotations.http.HttpEndpoint;
import akka.javasdk.http.HttpResponses;

/**
 * The genuinely static half of the console: the stylesheet and favicon, packaged with the service.
 *
 * <p>Pages themselves are generated per request, because a matrix built from live assessments
 * cannot be a file on the classpath.
 */
@HttpEndpoint
@Acl(allow = @Acl.Matcher(principal = Acl.Principal.INTERNET))
public class ConsoleAssetsEndpoint {

  @Get("/assets/**")
  public HttpResponse asset(HttpRequest request) {
    return HttpResponses.staticResource(request, "/assets/");
  }
}
