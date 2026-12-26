package io.github.ssfstudio.everlore.api;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.Util;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public record Participant(String role, UUID uuid, ResourceLocation entityType, Optional<String> name) {

    public static final String PLAYER = "player";
    public static final String VICTIM = "victim";
    public static final String KILLER = "killer";

    public static final Codec<Participant> CODEC = RecordCodecBuilder.create(fields -> fields.group(
            Codec.STRING.fieldOf("role").forGetter(Participant::role),
            UUIDUtil.CODEC.fieldOf("uuid").forGetter(Participant::uuid),
            ResourceLocation.CODEC.fieldOf("entity").forGetter(Participant::entityType),
            Codec.STRING.optionalFieldOf("name").forGetter(Participant::name)
    ).apply(fields, Participant::new));

    public Participant {
        Objects.requireNonNull(role, "role");
        Objects.requireNonNull(uuid, "uuid");
        Objects.requireNonNull(entityType, "entityType");
        Objects.requireNonNull(name, "name");
    }

    public static Participant of(String role, Entity entity) {
        boolean hasOwnName = entity instanceof Player || entity.hasCustomName();
        return new Participant(role, entity.getUUID(), EntityType.getKey(entity.getType()),
                hasOwnName ? Optional.of(entity.getName().getString()) : Optional.empty());
    }

    public Component displayName() {
        return name.<Component>map(Component::literal)
                .orElseGet(() -> Component.translatable(Util.makeDescriptionId("entity", entityType)));
    }
}
