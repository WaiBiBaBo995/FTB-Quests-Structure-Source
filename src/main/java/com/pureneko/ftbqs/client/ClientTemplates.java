// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 pureneko
package com.pureneko.ftbqs.client;

import com.pureneko.ftbqs.FTBQS;
import com.pureneko.ftbqs.Limits;
import com.pureneko.ftbqs.network.MediaNetwork;
import com.pureneko.ftbqs.server.TemplateValidation;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.Identifier;

public final class ClientTemplates {
  public static final class Entry {
    public CompoundTag nbt;
    public String error = "loading";
    public StructureView view;
    private byte[][] chunks;
    private int received, bytes;
    private long retryAt;
    private final long requested = System.currentTimeMillis();
  }

  private static final LinkedHashMap<Identifier, Entry> CACHE = new LinkedHashMap<>(32, .75f, true);
  private static final List<Identifier> CATALOG = new ArrayList<>();
  private static boolean catalogStarted, catalogComplete;
  private static int epoch;

  public static Entry get(Identifier id) {
    var entry = CACHE.get(id);
    if (entry != null
        && (entry.error.equals("timeout") || entry.error.equals("rate_limit"))
        && System.currentTimeMillis() >= entry.retryAt) {
      CACHE.remove(id);
      entry = null;
    }
    if (entry == null) {
      entry = new Entry();
      CACHE.put(id, entry);
      while (CACHE.size() > Limits.CACHE_ENTRIES.get())
        CACHE.remove(CACHE.keySet().iterator().next());
      if (Minecraft.getInstance().getConnection() != null)
        net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(
            new MediaNetwork.Request(id));
      else entry.error = "no_connection";
    } else if (entry.error.equals("loading")
        && System.currentTimeMillis() - entry.requested > 30000) {
      entry.error = "timeout";
      entry.retryAt = System.currentTimeMillis() + 5000;
    }
    return entry;
  }

  public static List<Identifier> catalogIds() {
    if (!catalogStarted && Minecraft.getInstance().getConnection() != null) {
      catalogStarted = true;
      net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(
          new MediaNetwork.CatalogRequest(0));
    }
    return List.copyOf(CATALOG);
  }

  public static boolean catalogComplete() {
    return catalogComplete;
  }

  public static int catalogSize() {
    return CATALOG.size();
  }

  public static void catalog(MediaNetwork.Catalog page) {
    if (page.epoch() != epoch || page.offset() != CATALOG.size()) return;
    CATALOG.addAll(page.ids());
    if (page.next() >= 0)
      net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(
          new MediaNetwork.CatalogRequest(page.next()));
    else catalogComplete = true;
  }

  public static void receive(MediaNetwork.Chunk chunk) {
    if (chunk.epoch() != epoch) return;
    Entry entry = CACHE.get(chunk.id());
    if (entry == null || entry.nbt != null || !entry.error.equals("loading")) return;
    if (!chunk.error().isEmpty()) {
      entry.error = chunk.error();
      entry.retryAt = System.currentTimeMillis() + 10000;
      return;
    }
    int maxChunks =
        (Limits.MAX_BYTES.get() + MediaNetwork.CHUNK_SIZE - 1) / MediaNetwork.CHUNK_SIZE;
    if (chunk.total() < 1
        || chunk.total() > maxChunks
        || chunk.index() < 0
        || chunk.index() >= chunk.total()) {
      entry.error = "size_limit";
      return;
    }
    if (entry.chunks == null) entry.chunks = new byte[chunk.total()][];
    if (entry.chunks.length != chunk.total() || entry.chunks[chunk.index()] != null) return;
    entry.chunks[chunk.index()] = chunk.bytes();
    entry.bytes += chunk.bytes().length;
    entry.received++;
    if (entry.bytes > Limits.MAX_BYTES.get()) {
      entry.error = "size_limit";
      entry.chunks = null;
      return;
    }
    if (entry.received != chunk.total()) return;
    var out = new ByteArrayOutputStream(entry.bytes);
    for (byte[] part : entry.chunks) out.writeBytes(part);
    entry.chunks = null;
    byte[] bytes = out.toByteArray();
    int generation = epoch;
    var budget =
        new TemplateValidation.Budget(
            Limits.MAX_DIMENSION.get(), Limits.MAX_VOLUME.get(), Limits.MAX_BLOCKS.get());
    CompletableFuture.supplyAsync(
            () -> {
              try {
                var nbt =
                    NbtIo.readCompressed(
                        new ByteArrayInputStream(bytes), NbtAccounter.create(64L * 1024 * 1024));
                TemplateValidation.validate(nbt, budget);
                return nbt;
              } catch (Exception e) {
                throw new java.util.concurrent.CompletionException(e);
              }
            })
        .whenComplete(
            (nbt, failure) ->
                Minecraft.getInstance()
                    .execute(
                        () -> {
                          if (generation != epoch || CACHE.get(chunk.id()) != entry) return;
                          if (failure != null) {
                            FTBQS.LOGGER.warn("Rejected structure {}", chunk.id(), failure);
                            entry.error = "invalid_nbt";
                          } else {
                            entry.nbt = nbt;
                            entry.error = "";
                          }
                        }));
  }

  public static void invalidate(int generation) {
    epoch = generation;
    CACHE.clear();
    CATALOG.clear();
    catalogStarted = catalogComplete = false;
  }

  public static void clear() {
    invalidate(0);
    MediaView.clearAll();
  }

  public static void resourceReload() {
    for (var entry : CACHE.values()) {
      entry.view = null;
      if (entry.nbt != null) entry.error = "";
    }
    MediaView.clearAll();
  }

  private ClientTemplates() {}
}
