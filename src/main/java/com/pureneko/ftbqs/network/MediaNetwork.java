// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 pureneko
package com.pureneko.ftbqs.network;

import com.pureneko.ftbqs.FTBQS;
import com.pureneko.ftbqs.client.ClientTemplates;
import com.pureneko.ftbqs.server.StructureService;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

public final class MediaNetwork {
  public static final int CHUNK_SIZE = 24576;

  public record Codec<T>(
      java.util.function.BiConsumer<FriendlyByteBuf, T> encode,
      java.util.function.Function<FriendlyByteBuf, T> decode) {
    static <T> Codec<T> of(
        java.util.function.BiConsumer<FriendlyByteBuf, T> encode,
        java.util.function.Function<FriendlyByteBuf, T> decode) {
      return new Codec<>(encode, decode);
    }
  }

  private static final net.minecraftforge.network.simple.SimpleChannel CHANNEL =
      net.minecraftforge.network.NetworkRegistry.newSimpleChannel(
          new ResourceLocation(FTBQS.ID, "media"), () -> "1", "1"::equals, "1"::equals);

  public record Request(ResourceLocation id) {
    public static final Codec<Request> CODEC =
        Codec.of(
            (b, p) -> b.writeResourceLocation(p.id), b -> new Request(b.readResourceLocation()));
  }

  public record CatalogRequest(int offset) {
    public static final Codec<CatalogRequest> CODEC =
        Codec.of((b, p) -> b.writeVarInt(p.offset), b -> new CatalogRequest(b.readVarInt()));
  }

  public record Catalog(int epoch, int offset, int next, List<ResourceLocation> ids) {
    public static final Codec<Catalog> CODEC =
        Codec.of(
            (b, p) -> {
              b.writeVarInt(p.epoch);
              b.writeVarInt(p.offset);
              b.writeVarInt(p.next);
              b.writeVarInt(p.ids.size());
              p.ids.forEach(b::writeResourceLocation);
            },
            b -> {
              int epoch = b.readVarInt(),
                  offset = b.readVarInt(),
                  next = b.readVarInt(),
                  count = b.readVarInt();
              if (count < 0 || count > 128)
                throw new IllegalArgumentException("Invalid catalog page");
              List<ResourceLocation> ids = new ArrayList<>(count);
              for (int i = 0; i < count; i++) ids.add(b.readResourceLocation());
              return new Catalog(epoch, offset, next, List.copyOf(ids));
            });
  }

  public record Chunk(
      ResourceLocation id, int epoch, int index, int total, String error, byte[] bytes) {
    public static final Codec<Chunk> CODEC =
        Codec.of(
            (b, p) -> {
              b.writeResourceLocation(p.id);
              b.writeVarInt(p.epoch);
              b.writeVarInt(p.index);
              b.writeVarInt(p.total);
              b.writeUtf(p.error, 128);
              b.writeByteArray(p.bytes);
            },
            b ->
                new Chunk(
                    b.readResourceLocation(),
                    b.readVarInt(),
                    b.readVarInt(),
                    b.readVarInt(),
                    b.readUtf(128),
                    b.readByteArray(CHUNK_SIZE)));
  }

  public record Invalidate(int epoch) {
    public static final Codec<Invalidate> CODEC =
        Codec.of((b, p) -> b.writeVarInt(p.epoch), b -> new Invalidate(b.readVarInt()));
  }

  private static <T> void register(
      int id,
      Class<T> type,
      Codec<T> codec,
      net.minecraftforge.network.NetworkDirection direction,
      java.util.function.BiConsumer<T, net.minecraftforge.network.NetworkEvent.Context> handler) {
    CHANNEL.registerMessage(
        id,
        type,
        (p, b) -> codec.encode().accept(b, p),
        codec.decode(),
        (p, supplier) -> {
          var context = supplier.get();
          context.enqueueWork(() -> handler.accept(p, context));
          context.setPacketHandled(true);
        },
        java.util.Optional.of(direction));
  }

  public static void register() {
    var server = net.minecraftforge.network.NetworkDirection.PLAY_TO_SERVER;
    var client = net.minecraftforge.network.NetworkDirection.PLAY_TO_CLIENT;
    register(
        0,
        Request.class,
        Request.CODEC,
        server,
        (p, c) -> StructureService.request(c.getSender(), p.id()));
    register(
        1,
        CatalogRequest.class,
        CatalogRequest.CODEC,
        server,
        (p, c) -> StructureService.catalog(c.getSender(), p.offset()));
    register(2, Catalog.class, Catalog.CODEC, client, (p, c) -> ClientTemplates.catalog(p));
    register(3, Chunk.class, Chunk.CODEC, client, (p, c) -> ClientTemplates.receive(p));
    register(
        4,
        Invalidate.class,
        Invalidate.CODEC,
        client,
        (p, c) -> ClientTemplates.invalidate(p.epoch()));
  }

  public static void sendToServer(Object payload) {
    CHANNEL.sendToServer(payload);
  }

  public static void sendToPlayer(ServerPlayer player, Object payload) {
    CHANNEL.send(net.minecraftforge.network.PacketDistributor.PLAYER.with(() -> player), payload);
  }

  private MediaNetwork() {}
}
