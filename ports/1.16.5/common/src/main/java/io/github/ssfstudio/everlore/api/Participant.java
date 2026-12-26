package io.github.ssfstudio.everlore.api;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.Util;
import net.minecraft.core.SerializableUUID;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.network.chat.TranslatableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public final class Participant {

    public static final String PLAYER = "player";
    public static final String VICTIM = "victim";
    public static final String KILLER = "killer";

    public static final Codec<Participant> CODEC = RecordCodecBuilder.create(fields -> fields.group(
            Codec.STRING.fieldOf("role").forGetter(Participant::role),
            SerializableUUID.CODEC.fieldOf("uuid").forGetter(Participant::uuid),
            ResourceLocation.CODEC.fieldOf("entity").forGetter(Participant::entityType),
            Codec.STRING.optionalFieldOf("name").forGetter(Participant::name)
    ).apply(fields, Participant::new));

    private final String role;
    private final UUID uuid;
    private final ResourceLocation entityType;
    private final Optional<String> name;

    public Participant(String role, UUID uuid, ResourceLocation entityType, Optional<String> name) {
        this.role = Objects.requireNonNull(role, "role");
        this.uuid = Objects.requireNonNull(uuid, "uuid");
        this.entityType = Objects.requireNonNull(entityType, "entityType");
        this.name = Objects.requireNonNull(name, "name");
    }

    public static Participant of(String role, Entity entity) {
        boolean hasOwnName = entity instanceof Player || entity.hasCustomName();
        return new Participant(role, entity.getUUID(), EntityType.getKey(entity.getType()),
                hasOwnName ? Optional.of(entity.getName().getString()) : Optional.empty());
    }

    public String role() {
        return role;
    }

    public UUID uuid() {
        return uuid;
    }

    public ResourceLocation entityType() {
        return entityType;
    }

    public Optional<String> name() {
        return name;
    }

    public Component displayName() {
        return name.<Component>map(TextComponent::new)
                .orElseGet(() -> new TranslatableComponent(Util.makeDescriptionId("entity", entityType)));
    }

    @Override
    public boolean equals(Object other) {
        if (!(other instanceof Participant)) {
            return false;
        }
        Participant participant = (Participant) other;
        return role.equals(participant.role) && uuid.equals(participant.uuid)
                && entityType.equals(participant.entityType) && name.equals(participant.name);
    }

    @Override
    public int hashCode() {
        return Objects.hash(role, uuid, entityType, name);
    }

    @Override
    public String toString() {
        return "Participant[role=" + role + ", uuid=" + uuid + ", entityType=" + entityType + ", name=" + name + "]";
    }
}
