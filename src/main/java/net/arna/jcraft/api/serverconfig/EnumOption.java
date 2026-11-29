package net.arna.jcraft.api.serverconfig;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import lombok.Getter;
import me.shedaniel.clothconfig2.api.ConfigBuilder;
import me.shedaniel.clothconfig2.impl.builders.AbstractFieldBuilder;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.Arrays;

@Getter
public class EnumOption<E extends Enum<?>> extends ConfigOption {
    private final Class<E> clazz;
    private E value;
    private final E defaultValue;

    public EnumOption(final Identifier key, final Identifier category, final Class<E> clazz, final E value) {
        this(key, category, null, clazz, value);
    }

    public EnumOption(final Identifier key, final Identifier category, final Identifier subcategory,
                      final Class<E> clazz, final E value) {
        super(key, category, subcategory);
        this.clazz = clazz;
        this.value = this.defaultValue = value;
    }

    public void setValue(final int ordinal) {
        E[] constants = clazz.getEnumConstants();
        if (constants == null || constants.length == 0) {
            return;
        }
        int clamped = Math.max(0, Math.min(ordinal, constants.length - 1));
        setValue(constants[clamped]);
    }

    public void setValue(final E value) {
        if (value != null) {
            this.value = value;
        }
    }

    @Override
    public void write(final FriendlyByteBuf buf) {
        buf.writeVarInt(value.ordinal());
    }

    @Override
    public void read(final FriendlyByteBuf buf) {
        setValue(buf.readVarInt());
    }

    @Override
    public JsonElement write() {
        return new JsonPrimitive(value.name());
    }

    @Override
    public void read(final JsonElement element) {
        String name = element.getAsString();
        value = Arrays.stream(clazz.getEnumConstants())
                .filter(e -> e.name().equals(name))
                .findFirst()
                .orElse(defaultValue);
    }

    @Override
    @Environment(EnvType.CLIENT)
    public AbstractFieldBuilder<?, ?, ?> createField(ConfigBuilder builder, Component name, Runnable markDirty) {
        return builder.entryBuilder().startEnumSelector(name, getClazz(), getValue())
                .setDefaultValue(getDefaultValue())
                .setSaveConsumer(e -> {
                    setValue(e.ordinal());
                    markDirty.run();
                });
    }
}
