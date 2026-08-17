package com.example.api;

import akka.http.javadsl.model.HttpEntity;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * Reads {@code application/x-www-form-urlencoded} bodies — the only body a form produces when
 * there is no JavaScript to build anything else.
 */
public final class FormData {

  private final Map<String, String> fields;

  private FormData(Map<String, String> fields) {
    this.fields = fields;
  }

  public static FormData parse(HttpEntity.Strict body) {
    var fields = new HashMap<String, String>();
    if (body == null) return new FormData(fields);
    var raw = body.getData().utf8String();
    for (var pair : raw.split("&")) {
      if (pair.isEmpty()) continue;
      var eq = pair.indexOf('=');
      if (eq < 0) {
        fields.put(decode(pair), "");
      } else {
        fields.put(decode(pair.substring(0, eq)), decode(pair.substring(eq + 1)));
      }
    }
    return new FormData(fields);
  }

  /** Returns the field's value, or null when it is absent or blank. */
  public String get(String name) {
    var value = fields.get(name);
    return value == null || value.isBlank() ? null : value.trim();
  }

  private static String decode(String raw) {
    return URLDecoder.decode(raw.replace('+', ' '), StandardCharsets.UTF_8);
  }
}
