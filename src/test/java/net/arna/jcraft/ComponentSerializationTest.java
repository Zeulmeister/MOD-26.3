package net.arna.jcraft;

import io.netty.buffer.Unpooled;
import net.arna.jcraft.api.attack.enums.MoveClass;
import net.arna.jcraft.fabric.common.component.impl.living.GunslingerComponentImpl;
import net.arna.jcraft.fabric.common.component.impl.living.MiscComponentImpl;
import net.arna.jcraft.fabric.common.component.impl.living.StandComponentImpl;
import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueOutput;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.ladysnake.cca.api.v3.component.sync.AutoSyncedComponent;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ComponentSerializationTest {
    private static RegistryAccess registries;

    @BeforeAll
    static void bootstrapMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        registries = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(VanillaRegistries.createWorldLookup())
                .forEach(pending -> pending.forEach(Holder.Reference::bindComponents));
    }

    private static void sync(AutoSyncedComponent sender, AutoSyncedComponent receiver) {
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries);
        try {
            sender.writeSyncPacket(buf, null);
            receiver.applySyncPacket(buf);
            assertEquals(0, buf.readableBytes());
        } finally {
            buf.release();
        }
    }

    private static GunslingerComponentImpl gunslinger() {
        return new GunslingerComponentImpl(null) {
            @Override public void sync(Entity entity) {} // The test delivers the packet explicitly.
        };
    }

    @Test
    void gunslingerSyncDispatchesThroughCca() {
        var sender = gunslinger();
        var receiver = gunslinger();
        sender.setHolsteredItem(new ItemStack(Items.DIAMOND_SWORD));
        sender.setFocusActive(true);
        sender.setFocus(17.5f);
        sync(sender, receiver);
        assertTrue(receiver.isFocusActive());
        assertEquals(17.5f, receiver.getFocus());
        assertTrue(ItemStack.matches(sender.getHolsteredItem(), receiver.getHolsteredItem()));
    }

    @Test
    void gunslingerNbtPersistsItemComponentsAndOmitsTransientFocus() {
        var sender = gunslinger();
        var receiver = gunslinger();
        var sword = new ItemStack(Items.DIAMOND_SWORD);
        sword.setDamageValue(19);
        sender.setHolsteredItem(sword);
        sender.setFocusActive(true);
        sender.setFocus(17.5f);
        float initialFocus = receiver.getFocus();

        var output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
        sender.writeData(output);
        var saved = output.buildResult();
        assertTrue(saved.getCompoundOrEmpty("JCraftData").contains("HolsteredItem"));
        receiver.readData(TagValueInput.create(ProblemReporter.DISCARDING, registries, saved));
        assertTrue(ItemStack.matches(sword, receiver.getHolsteredItem()));
        assertFalse(receiver.isFocusActive());
        assertEquals(initialFocus, receiver.getFocus());
        receiver.readData(TagValueInput.create(ProblemReporter.DISCARDING, registries, new CompoundTag()));
        assertTrue(receiver.getHolsteredItem().isEmpty());
    }

    @Test
    void standSyncTransfersSkinAndOriginProfileInOneUpdate() {
        var sender = new StandComponentImpl(null) {
            @Override public void sync(Entity entity) {}
        };
        var receiver = new StandComponentImpl(null);
        var tag = new CompoundTag();
        tag.putInt("Skin", 3);
        tag.putBoolean("Tagged", true);
        sender.readFromNbt(tag);
        sender.setOriginSlot(MoveClass.LIGHT, "jcraft:test_skill");
        sender.setOriginGlowRgb(0x123456);
        sender.setOriginSovereignFlight(true);
        sender.setOriginSafeBase(true);
        sender.saveOriginProfile(2, "Test");
        sync(sender, receiver);
        assertEquals(1, receiver.getOriginLoadoutVersion());
        assertEquals(3, receiver.getSkin());
        assertTrue(receiver.isTagged());
        assertEquals(sender.getOriginLoadout(), receiver.getOriginLoadout());
        assertEquals(sender.getOriginGlowRgb(), receiver.getOriginGlowRgb());
        assertTrue(receiver.isOriginSovereignFlight());
        assertTrue(receiver.isOriginSafeBase());
        assertEquals(sender.getOriginProfile(2), receiver.getOriginProfile(2));
    }

    @Test
    void originTogglesSyncAndPersistAndTossProtectionWorks() {
        var sender = new StandComponentImpl(null) {
            @Override public void sync(Entity entity) {}
        };
        var receiver = new StandComponentImpl(null);
        sender.setOriginSovereignFlight(true);
        sender.setOriginSafeBase(true);
        sync(sender, receiver);
        assertTrue(receiver.isOriginSovereignFlight());
        assertTrue(receiver.isOriginSafeBase());

        var tag = new CompoundTag();
        sender.writeToNbt(tag);
        assertTrue(tag.getBooleanOr("OriginSovereignFlight", false));
        assertTrue(tag.getBooleanOr("OriginSafeBase", false));
        tag.remove("Type");
        var loaded = new StandComponentImpl(null);
        loaded.readFromNbt(tag);
        assertTrue(loaded.isOriginSovereignFlight());
        assertTrue(loaded.isOriginSafeBase());

        assertTrue(net.arna.jcraft.common.util.JUtils.isProtectedFromToss(new ItemStack(Items.DIAMOND_PICKAXE)));
        assertTrue(net.arna.jcraft.common.util.JUtils.isProtectedFromToss(new ItemStack(Items.SHULKER_BOX)));
        assertTrue(net.arna.jcraft.common.util.JUtils.isProtectedFromToss(new ItemStack(Items.TOTEM_OF_UNDYING)));
        assertTrue(net.arna.jcraft.common.util.JUtils.isProtectedFromToss(new ItemStack(Items.NETHER_STAR)));
        assertFalse(net.arna.jcraft.common.util.JUtils.isProtectedFromToss(new ItemStack(Items.COBBLESTONE)));
        assertFalse(net.arna.jcraft.common.util.JUtils.isProtectedFromToss(new ItemStack(Items.ARROW)));
    }

    @Test
    void miscSyncTransfersPersistentAndTickStateAndClearsRemovedMaster() {
        var sender = new MiscComponentImpl(null) {
            @Override public void sync(Entity entity) {}

            @Override
            public void writeData(ValueOutput out) {
                fail("Misc sync must not prepend a persistence snapshot to its binary payload");
            }
        };
        var receiver = new MiscComponentImpl(null);
        var master = UUID.randomUUID();
        sender.startDamageTimer();
        sender.setSlavedTo(master);
        sender.setMetallicaIron(11f);
        sender.setAerosmithOverheat(2.5f);
        sender.setAttackSpeedMult(1.5f);
        sync(sender, receiver);
        assertTrue(receiver.isOnDamageTimer());
        assertEquals(master, receiver.getSlavedTo());
        assertEquals(11f, receiver.getMetallicaIron());
        assertEquals(2.5f, receiver.getAerosmithOverheat());
        assertEquals(1.5f, receiver.getAttackSpeedMult());
        sender.setSlavedTo(null);
        sync(sender, receiver);
        assertNull(receiver.getSlavedTo());
    }
}
