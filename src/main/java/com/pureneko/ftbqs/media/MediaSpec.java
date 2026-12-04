// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 pureneko
package com.pureneko.ftbqs.media;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;

/** Versioned, side-neutral metadata carried by FTB's ordinary image serialization. */
public record MediaSpec(
    Kind kind,
    ResourceLocation resource,
    ResourceLocation scene,
    String title,
    float yaw,
    float pitch,
    float zoom,
    int background,
    int width,
    int height) {
  public enum Kind {
    STRUCTURE,
    PONDER
  }

  public static final String PREFIX = "ftbqs:";
  public static final int MAX_SPEC_LENGTH = 12000;

  public MediaSpec {
    if (kind == null || resource == null)
      throw new IllegalArgumentException("Missing media resource");
    title = title == null ? "" : title;
    if (title.length() > 512) throw new IllegalArgumentException("Title too long");
    if (!Float.isFinite(yaw) || !Float.isFinite(pitch) || !Float.isFinite(zoom))
      throw new IllegalArgumentException("Non-finite view settings");
    yaw = net.minecraft.util.Mth.clamp(yaw, -180, 180);
    pitch = net.minecraft.util.Mth.clamp(pitch, -89, 89);
    zoom = net.minecraft.util.Mth.clamp(zoom, .1f, 8f);
    width = net.minecraft.util.Mth.clamp(width, 32, 1000);
    height = net.minecraft.util.Mth.clamp(height, 32, 1000);
  }

  public static MediaSpec defaults(Kind kind) {
    return new MediaSpec(
        kind,
        kind == Kind.PONDER
            ? new ResourceLocation("oak_planks")
            : new ResourceLocation("ftbqs", "sample_house"),
        kind == Kind.PONDER ? new ResourceLocation("ftbqs", "sample_house") : null,
        "",
        45,
        25,
        1,
        0,
        240,
        180);
  }

  public String encode() {
    JsonObject j = new JsonObject();
    j.addProperty("type", kind.name());
    j.addProperty("resource", resource.toString());
    if (scene != null) j.addProperty("scene", scene.toString());
    j.addProperty("title", title);
    j.addProperty("yaw", yaw);
    j.addProperty("pitch", pitch);
    j.addProperty("zoom", zoom);
    j.addProperty("background", background);
    j.addProperty("width", width);
    j.addProperty("height", height);
    return PREFIX
        + "v1:"
        + Base64.getUrlEncoder()
            .withoutPadding()
            .encodeToString(j.toString().getBytes(StandardCharsets.UTF_8));
  }

  /** Readable form also accepted in hand-written FTB description image tags. */
  public String readable() {
    return PREFIX
        + kind.name().toLowerCase(java.util.Locale.ROOT)
        + "/"
        + resource
        + "?title="
        + URLEncoder.encode(title, StandardCharsets.UTF_8)
        + (scene == null ? "" : ";scene=" + scene)
        + ";yaw="
        + yaw
        + ";pitch="
        + pitch
        + ";zoom="
        + zoom
        + ";background="
        + String.format("%08x", background);
  }

  public String descriptionTag() {
    return "{image:"
        + encode()
        + " width:"
        + width
        + " height:"
        + height
        + " align:center fit:true}";
  }

  public static Optional<MediaSpec> parse(String value) {
    if (value == null || value.length() > MAX_SPEC_LENGTH || !value.startsWith(PREFIX))
      return Optional.empty();
    try {
      if (value.startsWith(PREFIX + "v1:")) {
        var j =
            JsonParser.parseString(
                    new String(
                        Base64.getUrlDecoder().decode(value.substring(9)), StandardCharsets.UTF_8))
                .getAsJsonObject();
        return Optional.of(
            new MediaSpec(
                Kind.valueOf(j.get("type").getAsString()),
                new ResourceLocation(j.get("resource").getAsString()),
                j.has("scene") ? new ResourceLocation(j.get("scene").getAsString()) : null,
                j.has("title") ? j.get("title").getAsString() : "",
                number(j, "yaw", 45),
                number(j, "pitch", 25),
                number(j, "zoom", 1),
                j.has("background") ? j.get("background").getAsInt() : 0,
                (int) number(j, "width", 240),
                (int) number(j, "height", 180)));
      }
      String body = value.substring(PREFIX.length());
      int slash = body.indexOf('/');
      if (slash < 0) return Optional.empty();
      Kind kind = Kind.valueOf(body.substring(0, slash).toUpperCase(java.util.Locale.ROOT));
      String[] pieces = body.substring(slash + 1).split("\\?", 2);
      Map<String, String> p = new HashMap<>();
      if (pieces.length == 2)
        for (String pair : pieces[1].split("[&;]")) {
          String[] kv = pair.split("=", 2);
          if (kv.length == 2) p.put(kv[0], URLDecoder.decode(kv[1], StandardCharsets.UTF_8));
        }
      return Optional.of(
          new MediaSpec(
              kind,
              new ResourceLocation(pieces[0]),
              p.containsKey("scene") ? new ResourceLocation(p.get("scene")) : null,
              p.getOrDefault("title", ""),
              Float.parseFloat(p.getOrDefault("yaw", "45")),
              Float.parseFloat(p.getOrDefault("pitch", "25")),
              Float.parseFloat(p.getOrDefault("zoom", "1")),
              (int) Long.parseUnsignedLong(p.getOrDefault("background", "00000000"), 16),
              Integer.parseInt(p.getOrDefault("width", "240")),
              Integer.parseInt(p.getOrDefault("height", "180"))));
    } catch (RuntimeException ignored) {
      return Optional.empty();
    }
  }

  private static float number(JsonObject j, String key, float fallback) {
    return j.has(key) ? j.get(key).getAsFloat() : fallback;
  }
}
