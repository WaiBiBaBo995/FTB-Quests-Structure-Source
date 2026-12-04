// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 pureneko
package com.pureneko.ftbqs.network;

import com.pureneko.ftbqs.FTBQS;
import com.pureneko.ftbqs.client.ClientTemplates;
import com.pureneko.ftbqs.server.StructureService;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class MediaNetwork {
  public static final int CHUNK_SIZE = 24576;

  private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> type(String name) {
    return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(FTBQS.ID, name));
  }

  public record Request(ResourceLocation id) implements CustomPacketPayload {
    public static final Type<Request> TYPE = MediaNetwork.type("request");
    public static final StreamCodec<RegistryFriendlyByteBuf, Request> CODEC =
        StreamCodec.of(
            (b, p) -> b.writeResourceLocation(p.id), b -> new Request(b.readResourceLocation()));

    @Override
    public Type<Request> type() {
      return TYPE;
    }
  }

  public record CatalogRequest(int offset) implements CustomPacketPayload {
    public static final Type<CatalogRequest> TYPE = MediaNetwork.type("catalog_request");
    public static final StreamCodec<RegistryFriendlyByteBuf, CatalogRequest> CODEC =
        StreamCodec.of((b, p) -> b.writeVarInt(p.offset), b -> new CatalogRequest(b.readVarInt()));

    @Override
    public Type<CatalogRequest> type() {
      return TYPE;
    }
  }

  public record Catalog(int epoch, int offset, int next, List<ResourceLocation> ids)
      implements CustomPacketPayload {
    public static final Type<Catalog> TYPE = MediaNetwork.type("catalog");
    public static final StreamCodec<RegistryFriendlyByteBuf, Catalog> CODEC =
        StreamCodec.of(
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

    @Override
    public Type<Catalog> type() {
      return TYPE;
    }
  }

  public record Chunk(
      ResourceLocation id, int epoch, int index, int total, String error, byte[] bytes)
      implements CustomPacketPayload {
    public static final Type<Chunk> TYPE = MediaNetwork.type("chunk");
    public static final StreamCodec<RegistryFriendlyByteBuf, Chunk> CODEC =
        StreamCodec.of(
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

    @Override
    public Type<Chunk> type() {
      return TYPE;
    }
  }

  public record Invalidate(int epoch) implements CustomPacketPayload {
    public static final Type<Invalidate> TYPE = MediaNetwork.type("invalidate");
    public static final StreamCodec<RegistryFriendlyByteBuf, Invalidate> CODEC =
        StreamCodec.of((b, p) -> b.writeVarInt(p.epoch), b -> new Invalidate(b.readVarInt()));

    @Override
    public Type<Invalidate> type() {
      return TYPE;
    }
  }

  public static void register(RegisterPayloadHandlersEvent event) {
    var r = event.registrar("1");
    r.playToServer(
        Request.TYPE,
        Request.CODEC,
        (p, ctx) -> StructureService.request((ServerPlayer) ctx.player(), p.id));
    r.playToServer(
        CatalogRequest.TYPE,
        CatalogRequest.CODEC,
        (p, ctx) -> StructureService.catalog((ServerPlayer) ctx.player(), p.offset));
    r.playToClient(Catalog.TYPE, Catalog.CODEC, (p, ctx) -> ClientTemplates.catalog(p));
    r.playToClient(Chunk.TYPE, Chunk.CODEC, (p, ctx) -> ClientTemplates.receive(p));
    r.playToClient(
        Invalidate.TYPE, Invalidate.CODEC, (p, ctx) -> ClientTemplates.invalidate(p.epoch));
  }

  private MediaNetwork() {}
}
