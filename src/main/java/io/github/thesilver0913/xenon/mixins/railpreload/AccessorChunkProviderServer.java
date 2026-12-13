package io.github.thesilver0913.xenon.mixins.railpreload;

import net.minecraft.world.chunk.storage.IChunkLoader;
import net.minecraft.world.gen.ChunkProviderServer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** チャンクがディスクにあるかを調べるのに使う（まだ作られていないチャンクは先読みしない） */
@Mixin(ChunkProviderServer.class)
public interface AccessorChunkProviderServer {

    @Accessor("currentChunkLoader")
    IChunkLoader xenon$getCurrentChunkLoader();
}
