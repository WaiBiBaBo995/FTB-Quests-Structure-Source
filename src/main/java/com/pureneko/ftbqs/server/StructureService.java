// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 pureneko
package com.pureneko.ftbqs.server;

import com.pureneko.ftbqs.FTBQS;
import com.pureneko.ftbqs.Limits;
import com.pureneko.ftbqs.network.MediaNetwork;
import java.io.ByteArrayInputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.network.PacketDistributor;

public final class StructureService {
  private record Result(byte[] data, String error) {}

  private static final Map<Identifier, CompletableFuture<Result>> CACHE = new ConcurrentHashMap<>();
  private static final Map<UUID, Rate> RATES = new HashMap<>();
  private static List<Identifier> catalog;
  private static int epoch;

  private static final class Rate {
    long start = System.nanoTime();
    int count;
  }

  public static void onDatapackSync(OnDatapackSyncEvent event) {
    if (event.getPlayer() == null) {
      epoch++;
      CACHE.clear();
      catalog = null;
      RATES.clear();
      for (var player : event.getPlayerList().getPlayers())
        PacketDistributor.sendToPlayer(player, new MediaNetwork.Invalidate(epoch));
    } else PacketDistributor.sendToPlayer(event.getPlayer(), new MediaNetwork.Invalidate(epoch));
  }

  public static void onServerStopped(ServerStoppedEvent event) {
    CACHE.clear();
    RATES.clear();
    catalog = null;
    epoch = 0;
  }

  private static boolean permitted(ServerPlayer player) {
    Rate r = RATES.computeIfAbsent(player.getUUID(), k -> new Rate());
    long now = System.nanoTime();
    if (now - r.start > 10_000_000_000L) {
      r.start = now;
      r.count = 0;
    }
    return ++r.count <= 128;
  }

  public static void catalog(ServerPlayer player, int offset) {
    if (!permitted(player) || offset < 0) return;
    if (catalog == null) {
      catalog =
          player
              .level()
              .getServer()
              .getResourceManager()
              .listResources("structure", id -> id.getPath().endsWith(".nbt"))
              .keySet()
              .stream()
              .map(
                  id ->
                      Identifier.fromNamespaceAndPath(
                          id.getNamespace(),
                          id.getPath().substring("structure/".length(), id.getPath().length() - 4)))
              .sorted()
              .toList();
    }
    if (offset > catalog.size()) return;
    // Bound each page by both count and wire length, even for unusually long resource names.
    int end = offset, budget = 0;
    while (end < catalog.size()
        && end - offset < 128
        && budget + catalog.get(end).toString().length() < 16000) {
      budget += catalog.get(end).toString().length();
      end++;
    }
    if (end == offset && end < catalog.size()) end++;
    PacketDistributor.sendToPlayer(
        player,
        new MediaNetwork.Catalog(
            epoch,
            offset,
            end < catalog.size() ? end : -1,
            List.copyOf(catalog.subList(offset, end))));
  }

  public static void request(ServerPlayer player, Identifier id) {
    if (!permitted(player)) {
      fail(player, id, "rate_limit");
      return;
    }
    var manager = player.level().getServer().getResourceManager();
    int generation = epoch;
    var budget =
        new TemplateValidation.Budget(
            Limits.MAX_DIMENSION.get(), Limits.MAX_VOLUME.get(), Limits.MAX_BLOCKS.get());
    int maxBytes = Limits.MAX_BYTES.get();
    // Bound the shared cache independently of client requests.
    if (CACHE.size() >= 64 && !CACHE.containsKey(id)) CACHE.clear();
    CACHE
        .computeIfAbsent(
            id,
            key ->
                CompletableFuture.supplyAsync(
                    () -> {
                      var resourceId =
                          Identifier.fromNamespaceAndPath(
                              key.getNamespace(), "structure/" + key.getPath() + ".nbt");
                      var resource = manager.getResource(resourceId);
                      if (resource.isEmpty()) return new Result(new byte[0], "not_found");
                      try (var in = resource.get().open()) {
                        byte[] bytes = in.readNBytes(maxBytes + 1);
                        if (bytes.length > maxBytes) return new Result(new byte[0], "size_limit");
                        var nbt =
                            NbtIo.readCompressed(
                                new ByteArrayInputStream(bytes),
                                NbtAccounter.create(64L * 1024 * 1024));
                        TemplateValidation.validate(nbt, budget);
                        return new Result(bytes, "");
                      } catch (IllegalArgumentException e) {
                        return new Result(new byte[0], e.getMessage());
                      } catch (Exception e) {
                        FTBQS.LOGGER.warn("Unable to read structure {}", id, e);
                        return new Result(new byte[0], "invalid_nbt");
                      }
                    }))
        .thenAccept(
            result ->
                player
                    .level()
                    .getServer()
                    .execute(
                        () -> {
                          if (player.hasDisconnected() || generation != epoch) return;
                          if (!result.error.isEmpty()) {
                            fail(player, id, result.error);
                            return;
                          }
                          int total =
                              Math.max(
                                  1,
                                  (result.data.length + MediaNetwork.CHUNK_SIZE - 1)
                                      / MediaNetwork.CHUNK_SIZE);
                          for (int i = 0; i < total; i++) {
                            byte[] chunk =
                                java.util.Arrays.copyOfRange(
                                    result.data,
                                    i * MediaNetwork.CHUNK_SIZE,
                                    Math.min(
                                        result.data.length, (i + 1) * MediaNetwork.CHUNK_SIZE));
                            PacketDistributor.sendToPlayer(
                                player,
                                new MediaNetwork.Chunk(id, generation, i, total, "", chunk));
                          }
                        }));
  }

  private static void fail(ServerPlayer player, Identifier id, String error) {
    PacketDistributor.sendToPlayer(
        player, new MediaNetwork.Chunk(id, epoch, 0, 1, error, new byte[0]));
  }

  private StructureService() {}
}
