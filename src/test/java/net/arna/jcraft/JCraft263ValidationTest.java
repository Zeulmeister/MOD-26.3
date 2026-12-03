package net.arna.jcraft;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.arna.jcraft.api.attack.enums.MoveInputType;
import net.arna.jcraft.client.combat.CombatInputBuffer;
import net.arna.jcraft.client.zoom.StarPlatinumPrecisionHandler;
import net.arna.jcraft.common.combat.TimeStopKineticPhysicsHandler;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public final class JCraft263ValidationTest {

    private static final Path RESOURCES_ROOT = Path.of("src/main/resources");
    @BeforeAll
    static void bootstrapMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static List<Path> collectJsonFiles(Path dir) throws IOException {
        assertTrue(Files.isDirectory(dir), "Expected directory to exist: " + dir);
        try (Stream<Path> stream = Files.walk(dir)) {
            return stream
                    .filter(Files::isRegularFile)
                    .filter(p -> p.toString().endsWith(".json"))
                    .sorted()
                    .toList();
        }
    }

    private static JsonObject parseJsonObject(Path path) throws IOException {
        String raw = Files.readString(path, StandardCharsets.UTF_8);
        JsonElement el = JsonParser.parseString(raw);
        assertTrue(el.isJsonObject(), "Expected JSON object in " + path);
        return el.getAsJsonObject();
    }

    @Test
    void verifyAllStandsSpecsEvolutionsAndMovesetsPresentAndValid() throws IOException {
        List<Path> stands = collectJsonFiles(RESOURCES_ROOT.resolve("data/jcraft/stands"));
        assertEquals(38, stands.size(), "All 38 Stands must be present in data/jcraft/stands");
        for (Path stand : stands) {
            parseJsonObject(stand);
        }
        JsonObject possessed = parseJsonObject(RESOURCES_ROOT.resolve("data/jcraft/stands/silver_chariot_possessed.json"));
        assertFalse(possessed.get("obtainable").getAsBoolean(), "Possessed Silver Chariot is a variant");

        List<Path> specs = collectJsonFiles(RESOURCES_ROOT.resolve("data/jcraft/specs"));
        assertEquals(5, specs.size(), "All 5 Specs must be present in data/jcraft/specs");
        for (Path spec : specs) {
            parseJsonObject(spec);
        }

        List<Path> evolutions = collectJsonFiles(RESOURCES_ROOT.resolve("data/jcraft/evolutions"));
        assertEquals(9, evolutions.size(), "All 9 Evolutions must be present in data/jcraft/evolutions");
        for (Path evo : evolutions) {
            parseJsonObject(evo);
        }

        List<Path> movesets = collectJsonFiles(RESOURCES_ROOT.resolve("data/jcraft/movesets"));
        assertTrue(movesets.size() >= 298, "All 298+ Movesets must be present in data/jcraft/movesets");
        int holdableCount = 0;
        for (Path moveset : movesets) {
            String content = Files.readString(moveset, StandardCharsets.UTF_8);
            parseJsonObject(moveset);
            if (content.contains("\"is_holdable\": true") || content.contains("\"is_holdable\":true")) {
                holdableCount++;
            }
        }
        assertTrue(holdableCount >= 12, "Custom is_holdable moveset customizations from Zeulmeister/MOD must be preserved");
    }

    @Test
    void verifyMc263AssetsWorldgenTradesAndTranslations() throws IOException {
        List<Path> items = collectJsonFiles(RESOURCES_ROOT.resolve("assets/jcraft/items"));
        assertEquals(229, items.size(), "All 229 MC 26.3 item definitions must be present");
        for (Path item : items) {
            parseJsonObject(item);
        }

        List<Path> recipes = collectJsonFiles(RESOURCES_ROOT.resolve("data/jcraft/recipe"));
        assertEquals(58, recipes.size(), "All 58 MC 26.3 recipes must be present");

        List<Path> lootTables = collectJsonFiles(RESOURCES_ROOT.resolve("data/jcraft/loot_table"));
        assertEquals(28, lootTables.size(), "All 28 MC 26.3 loot tables must be present");

        List<Path> advancements = collectJsonFiles(RESOURCES_ROOT.resolve("data/jcraft/advancement"));
        assertEquals(80, advancements.size(), "All 80 MC 26.3 advancements must be present");

        List<Path> trades = collectJsonFiles(RESOURCES_ROOT.resolve("data/jcraft/villager_trade/cartographer"));
        assertEquals(4, trades.size(), "All 4 data-driven MC 26.3 cartographer villager trades must be present");

        List<Path> postEffects = collectJsonFiles(RESOURCES_ROOT.resolve("assets/jcraft/post_effect"));
        assertEquals(4, postEffects.size(), "All 4 native MC 26.3 RenderPearl post_effects must be present");
        for (Path pe : postEffects) {
            JsonObject obj = parseJsonObject(pe);
            assertTrue(obj.has("passes"), "post_effect must declare passes: " + pe);
        }

        for (String shaderName : List.of("za_warudo.fsh", "time_erase.fsh", "bites_the_dust.fsh", "color_shift.fsh")) {
            Path shaderPath = RESOURCES_ROOT.resolve("assets/jcraft/shaders/post/" + shaderName);
            assertTrue(Files.isRegularFile(shaderPath), "Missing shader: " + shaderPath);
            String glsl = Files.readString(shaderPath, StandardCharsets.UTF_8);
            assertTrue(glsl.contains("#version 330"), "Shader must target GLSL #version 330 for RenderPearl 26.3: " + shaderName);
            assertTrue(glsl.contains("layout(std140)"), "Shader must use std140 UBO layout for RenderPearl 26.3: " + shaderName);
        }

        for (String lang : List.of("en_us.json", "pt_br.json")) {
            JsonObject langJson = parseJsonObject(RESOURCES_ROOT.resolve("assets/jcraft/lang/" + lang));
            assertTrue(langJson.has("key.jcraft.radial_menu"), "Missing radial menu key in " + lang);
            assertTrue(langJson.has("jcraft.config.title"), "Missing config screen title in " + lang);
            assertTrue(langJson.has("jcraft.radial.title"), "Missing radial wheel title in " + lang);
            assertTrue(langJson.has("jcraft.hud.pilot_active"), "Missing pilot HUD key in " + lang);
        }
    }

    @Test
    void verifyFabricModJsonEntrypointsAndMixins() throws Exception {
        Path processedModJson = Path.of("build/resources/main/fabric.mod.json");
        JsonObject modJson = parseJsonObject(Files.exists(processedModJson)
                ? processedModJson
                : RESOURCES_ROOT.resolve("fabric.mod.json"));

        assertEquals("jcraft", modJson.get("id").getAsString(), "Mod ID");
        assertTrue(modJson.get("description").getAsString().contains("30 Stands jogáveis"));
        assertEquals("jcraft.classtweaker", modJson.get("accessWidener").getAsString(), "AccessWidener/ClassTweaker");

        JsonObject depends = modJson.getAsJsonObject("depends");
        assertEquals("~26.3", depends.get("minecraft").getAsString(), "MC version dependency");
        assertEquals(">=25", depends.get("java").getAsString(), "Java version dependency");

        JsonArray cca = modJson.getAsJsonObject("custom").getAsJsonArray("cardinal-components");
        assertEquals(16, cca.size(), "All 16 Cardinal Components IDs must be registered in fabric.mod.json");

        ClassLoader cl = JCraft263ValidationTest.class.getClassLoader();
        JsonObject entrypoints = modJson.getAsJsonObject("entrypoints");
        for (String epKey : List.of("main", "client", "cardinal-components", "terrablender", "modmenu")) {
            JsonArray arr = entrypoints.getAsJsonArray(epKey);
            assertTrue(arr != null && arr.size() > 0, "Missing entrypoint group: " + epKey);
            for (JsonElement el : arr) {
                String className = el.getAsString();
                Class<?> clazz = Class.forName(className, false, cl);
                assertTrue(clazz != null, "Entrypoint class must load: " + className);
            }
        }

        JsonObject mixinsJson = parseJsonObject(RESOURCES_ROOT.resolve("jcraft.mixins.json"));
        assertEquals("JAVA_25", mixinsJson.get("compatibilityLevel").getAsString(), "Mixin CompatibilityLevel");
        String pkg = mixinsJson.get("package").getAsString();

        int totalMixins = 0;
        for (String group : List.of("mixins", "client")) {
            JsonArray list = mixinsJson.getAsJsonArray(group);
            assertTrue(list != null && list.size() > 0, "Mixin group must not be empty: " + group);
            for (JsonElement el : list) {
                String fqcn = pkg + "." + el.getAsString();
                String resourcePath = fqcn.replace('.', '/') + ".class";
                ClassNode classNode = new ClassNode();
                try (InputStream in = cl.getResourceAsStream(resourcePath)) {
                    assertTrue(in != null, "Compiled mixin bytecode must exist on classpath: " + fqcn);
                    new ClassReader(in).accept(classNode, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG);
                }

                AnnotationNode mixinNode = null;
                if (classNode.invisibleAnnotations != null) {
                    for (AnnotationNode ann : classNode.invisibleAnnotations) {
                        if ("Lorg/spongepowered/asm/mixin/Mixin;".equals(ann.desc)) {
                            mixinNode = ann;
                            break;
                        }
                    }
                }
                assertTrue(mixinNode != null, "Class must carry @Mixin bytecode annotation: " + fqcn);

                List<String> targetInternalNames = new ArrayList<>();
                if (mixinNode.values != null) {
                    for (int i = 0; i < mixinNode.values.size(); i += 2) {
                        String key = (String) mixinNode.values.get(i);
                        Object val = mixinNode.values.get(i + 1);
                        if ("value".equals(key) && val instanceof List<?> types) {
                            for (Object t : types) {
                                targetInternalNames.add(((Type) t).getInternalName());
                            }
                        } else if ("targets".equals(key) && val instanceof List<?> names) {
                            for (Object n : names) {
                                targetInternalNames.add(((String) n).replace('.', '/'));
                            }
                        }
                    }
                }
                assertTrue(!targetInternalNames.isEmpty(), "@Mixin must specify at least one target class: " + fqcn);
                for (String targetInternal : targetInternalNames) {
                    assertTrue(
                            cl.getResource(targetInternal + ".class") != null,
                            "@Mixin target class must exist in MC 26.3: " + targetInternal + " (from " + fqcn + ")"
                    );
                }
                totalMixins++;
            }
        }
        assertEquals(39, totalMixins, "All 39 common + client Mixins must be registered and bytecode-verified");
    }

    @Test
    void verifyKineticTimeStopPhysicsMath() {
        Vec3 initial = new Vec3(1.2, 0.0, 0.0);
        // Tick 0 at distance 0.6m (< 1.8m): maintains full launch velocity
        Vec3 inWindow = TimeStopKineticPhysicsHandler.computeDeceleratedVelocity(initial, 0.6, 0);
        assertEquals(initial, inWindow, "Projectile inside 1.8m launch window retains initial velocity");

        // Once distance >= 1.8m, decelerates smoothly to Vec3.ZERO
        Vec3 current = initial;
        double distance = 1.85;
        int ticks = 2;
        while (current.lengthSqr() > 0.0 && ticks < 30) {
            Vec3 next = TimeStopKineticPhysicsHandler.computeDeceleratedVelocity(current, distance, ticks);
            assertTrue(next.length() <= current.length(), "Kinetic deceleration must be monotonically non-increasing");
            current = next;
            distance += current.length();
            ticks++;
        }
        assertEquals(Vec3.ZERO, current, "Projectile must smoothly reach full mid-air suspension (Vec3.ZERO)");
        assertTrue(ticks >= 6 && ticks <= 25, "Deceleration to suspension should take a smooth visual window of ticks");

        Vec3 released = TimeStopKineticPhysicsHandler.computeReleaseVelocity(new Vec3(2.0, 0.0, 0.0));
        assertEquals(2.5, released.x, 1.0E-6, "Released Time Stop projectile must carry +25% (1.25x) kinetic momentum");
        assertEquals(0.0, released.y, 1.0E-6, "Released Y velocity");
        assertEquals(0.0, released.z, 1.0E-6, "Released Z velocity");
    }

    @Test
    void verifySmartCombatInputBufferWindowAndExpiry() {

        CombatInputBuffer.clear();
        assertTrue(!CombatInputBuffer.hasBufferedMove(), "Buffer initially empty");

        CombatInputBuffer.recordInput(MoveInputType.HEAVY);
        assertTrue(CombatInputBuffer.hasBufferedMove(), "Buffer recorded HEAVY");
        assertEquals(CombatInputBuffer.BUFFER_WINDOW_TICKS, CombatInputBuffer.getRemainingTicks(), "6-tick window");

        assertTrue(CombatInputBuffer.stepBuffer(false) == null, "Tick 1 stunned");
        assertTrue(CombatInputBuffer.stepBuffer(false) == null, "Tick 2 stunned");
        assertTrue(CombatInputBuffer.stepBuffer(false) == null, "Tick 3 stunned");
        assertTrue(CombatInputBuffer.hasBufferedMove(), "Still buffered after 3 ticks");

        assertEquals(MoveInputType.HEAVY, CombatInputBuffer.stepBuffer(true), "Dispatches HEAVY on frame 0 of recovery");
        assertTrue(!CombatInputBuffer.hasBufferedMove(), "Cleared after dispatch");

        CombatInputBuffer.recordInput(MoveInputType.ULTIMATE);
        for (int i = 0; i < CombatInputBuffer.BUFFER_WINDOW_TICKS; i++) {
            assertTrue(CombatInputBuffer.stepBuffer(false) == null, "Expiry countdown tick " + i);
        }
        assertTrue(!CombatInputBuffer.hasBufferedMove(), "Buffered move must expire after 6 ticks without ghost firing");
        assertTrue(CombatInputBuffer.stepBuffer(true) == null, "Nothing fires after expiry");
    }

    @Test
    void verifyStarPlatinumPrecisionZoomCurve() {
        assertEquals(1.0, StarPlatinumPrecisionHandler.computeFovMultiplier(0.0f), 1.0E-6, "FOV at progress 0");
        assertEquals(0.20, StarPlatinumPrecisionHandler.computeFovMultiplier(1.0f), 1.0E-6, "FOV at progress 1 (5x zoom)");

        double prev = 1.0;
        for (int step = 1; step <= 10; step++) {
            float t = step / 10.0f;
            double cur = StarPlatinumPrecisionHandler.computeFovMultiplier(t);
            assertTrue(cur < prev, "Precision zoom FOV curve must decrease smoothly and monotonically");
            prev = cur;
        }
    }

    @Test
    void verifySptwHairTexturesTimeSkipSafetyAndVelocityClamp() throws Exception {
        // 1. SPTW dedicated hair textures (all 4 skins + out-of-bounds clamping)
        for (int skin = 0; skin < 4; skin++) {
            String suffix = skin == 0 ? "default_hair.png" : "skin" + skin + "_hair.png";
            var sptwHair = net.arna.jcraft.client.renderer.entity.layer.SPHairLayer.getHairTexture(true, skin);
            assertEquals("jcraft:textures/entity/stands/star_platinum_the_world/" + suffix, sptwHair.toString(),
                    "SPTW hair texture path for skin " + skin);
            assertTrue(Files.exists(RESOURCES_ROOT.resolve("assets/jcraft/" + sptwHair.getPath())),
                    "SPTW hair texture file must exist: " + sptwHair.getPath());

            var spHair = net.arna.jcraft.client.renderer.entity.layer.SPHairLayer.getHairTexture(false, skin);
            assertEquals("jcraft:textures/entity/stands/star_platinum/" + suffix, spHair.toString(),
                    "SP hair texture path for skin " + skin);
        }
        assertEquals(
                "jcraft:textures/entity/stands/star_platinum_the_world/default_hair.png",
                net.arna.jcraft.client.renderer.entity.layer.SPHairLayer.getHairTexture(true, -5).toString(),
                "SPTW hair skin lower clamp"
        );
        assertEquals(
                "jcraft:textures/entity/stands/star_platinum_the_world/skin3_hair.png",
                net.arna.jcraft.client.renderer.entity.layer.SPHairLayer.getHairTexture(true, 99).toString(),
                "SPTW hair skin upper clamp"
        );

        // 2. TimeStop accumulated velocity clamping
        Vec3 huge = new Vec3(20.0, 0.0, 0.0);
        Vec3 clamped = net.arna.jcraft.common.component.impl.entity.CommonTimeStopComponentImpl.clampAccumulatedVelocity(huge);
        assertEquals(net.arna.jcraft.common.component.impl.entity.CommonTimeStopComponentImpl.MAX_ACCUMULATED_LAUNCH_SPEED,
                clamped.length(), 1.0E-6, "Time Stop accumulated velocity clamped at max speed");
        Vec3 normal = new Vec3(1.0, 0.5, 0.0);
        assertEquals(normal, net.arna.jcraft.common.component.impl.entity.CommonTimeStopComponentImpl.clampAccumulatedVelocity(normal),
                "Normal Time Stop velocity preserved");

        // 3. TimeSkip safe block-face backoff (wall / ceiling / floor / miss)
        var wallHit = new net.minecraft.world.phys.BlockHitResult(
                new Vec3(10.0, 65.0, 0.0), net.minecraft.core.Direction.WEST, new net.minecraft.core.BlockPos(10, 65, 0), false);
        Vec3 safeWall = net.arna.jcraft.common.attack.moves.shared.TimeSkipMove.computeSafeTeleportPos(wallHit, 0.6, 1.8);
        assertTrue(safeWall.x < 9.7, "TimeSkip backs off from WEST wall face (x=" + safeWall.x + ")");

        var ceilHit = new net.minecraft.world.phys.BlockHitResult(
                new Vec3(0.0, 70.0, 0.0), net.minecraft.core.Direction.DOWN, new net.minecraft.core.BlockPos(0, 70, 0), false);
        Vec3 safeCeil = net.arna.jcraft.common.attack.moves.shared.TimeSkipMove.computeSafeTeleportPos(ceilHit, 0.6, 1.8);
        assertEquals(70.0 - 1.85, safeCeil.y, 1.0E-6, "TimeSkip backs off below ceiling by entity height + 0.05");

        var floorHit = new net.minecraft.world.phys.BlockHitResult(
                new Vec3(0.0, 64.0, 0.0), net.minecraft.core.Direction.UP, new net.minecraft.core.BlockPos(0, 63, 0), false);
        Vec3 safeFloor = net.arna.jcraft.common.attack.moves.shared.TimeSkipMove.computeSafeTeleportPos(floorHit, 0.6, 1.8);
        assertEquals(64.05, safeFloor.y, 1.0E-6, "TimeSkip offsets slightly above floor");

        var missHit = net.minecraft.world.phys.BlockHitResult.miss(
                new Vec3(14.0, 65.0, 0.0), net.minecraft.core.Direction.EAST, new net.minecraft.core.BlockPos(14, 65, 0));
        assertEquals(new Vec3(14.0, 65.0, 0.0),
                net.arna.jcraft.common.attack.moves.shared.TimeSkipMove.computeSafeTeleportPos(missHit, 0.6, 1.8),
                "TimeSkip miss teleports to exact end location");
    }

    @Test
    void verifyNonStandMechanicsAndMixins() throws Exception {
        ClassLoader cl = JCraft263ValidationTest.class.getClassLoader();

        // 1. MainMenuScreen overrides MC 26.3 extractLabels (not dead 1.20 renderLabels)
        try (InputStream in = cl.getResourceAsStream("net/arna/jcraft/client/gui/screen/MainMenuScreen.class")) {
            assertTrue(in != null, "MainMenuScreen.class must exist");
            ClassReader cr = new ClassReader(in);
            ClassNode cn = new ClassNode();
            cr.accept(cn, 0);
            boolean hasExtractLabels = cn.methods.stream().anyMatch(m -> "extractLabels".equals(m.name));
            boolean hasDeadRenderLabels = cn.methods.stream().anyMatch(m -> "renderLabels".equals(m.name));
            assertTrue(hasExtractLabels, "MainMenuScreen must override MC 26.3 extractLabels");
            assertTrue(!hasDeadRenderLabels, "MainMenuScreen must not keep dead 1.20 renderLabels method");
        }

        // 2. Cinderella's Kiss enchantment JSON supports jcraft:cinderella_mask
        JsonObject ckJson = JsonParser.parseString(Files.readString(
                RESOURCES_ROOT.resolve("data/jcraft/enchantment/cinderellas_kiss.json"), StandardCharsets.UTF_8)).getAsJsonObject();
        assertEquals("jcraft:cinderella_mask", ckJson.get("supported_items").getAsString(),
                "cinderellas_kiss enchantment must support jcraft:cinderella_mask");
        assertEquals(3, ckJson.get("max_level").getAsInt(), "cinderellas_kiss max_level must be 3");

        // 3. Restored non-Stand mixins are registered in jcraft.mixins.json
        JsonObject mixinJson = JsonParser.parseString(Files.readString(
                RESOURCES_ROOT.resolve("jcraft.mixins.json"), StandardCharsets.UTF_8)).getAsJsonObject();
        List<String> commonMixins = new ArrayList<>();
        for (JsonElement e : mixinJson.getAsJsonArray("mixins")) {
            commonMixins.add(e.getAsString());
        }
        for (String required : List.of("AnvilMenuMixin", "CombatTrackerAccessor", "FoodDataMixin", "GrindstoneMenuMixin",
                "GrindstoneSlotMixin", "ItemUseMixin", "VillagerEntityMixin")) {
            assertTrue(commonMixins.contains(required), "jcraft.mixins.json must include restored mixin: " + required);
        }

        // 4. Peacemaker decouples client key lookups via setClientKeySuppliers (zero client classes in common)
        try (InputStream in = cl.getResourceAsStream("net/arna/jcraft/common/item/Peacemaker.class")) {
            assertTrue(in != null, "Peacemaker.class must exist");
            ClassReader cr = new ClassReader(in);
            ClassNode cn = new ClassNode();
            cr.accept(cn, 0);
            assertTrue(cn.methods.stream().anyMatch(m -> "getShots".equals(m.name)),
                    "Peacemaker must define getShots(ItemStack)");
            assertTrue(cn.methods.stream().anyMatch(m -> "setClientKeySuppliers".equals(m.name)),
                    "Peacemaker must define setClientKeySuppliers(...)");
            assertTrue(cn.methods.stream().anyMatch(m -> "getFireKey".equals(m.name))
                            && cn.methods.stream().anyMatch(m -> "getAimKey".equals(m.name))
                            && cn.methods.stream().anyMatch(m -> "getReloadKey".equals(m.name)),
                    "Peacemaker must expose getFireKey/getAimKey/getReloadKey");
        }
        assertTrue(cl.getResource("net/arna/jcraft/common/item/Peacemaker$ClientKeys.class") == null,
                "Legacy Peacemaker$ClientKeys inner class must be removed from common");

        // 5. CinderellasKissEnchantment handles null/empty cleanly
        assertEquals(0, net.arna.jcraft.common.enchantments.CinderellasKissEnchantment.getCKLevel(null),
                "getCKLevel(null) returns 0");
        assertTrue(net.arna.jcraft.common.enchantments.CinderellasKissEnchantment.getCKHolder(null) == null,
                "getCKHolder(null) returns null");
    }

    @Test
    void verifyStandUserPosesAndArmSafety() throws Exception {
        ClassLoader cl = JCraft263ValidationTest.class.getClassLoader();
        net.arna.jcraft.api.pose.PoseModifiers.register();

        // 1. All Stand pose JSONs must parse cleanly through PoseModifiers.CODEC
        Path posesDir = RESOURCES_ROOT.resolve("assets/jcraft/poses");
        List<Path> poseFiles;
        try (var stream = Files.walk(posesDir)) {
            poseFiles = stream.filter(p -> p.getFileName().toString().equals("humanoid.json")).sorted().toList();
        }
        assertTrue(poseFiles.size() >= 7, "Expected at least 7 Stand humanoid pose JSONs, found " + poseFiles.size());
        for (Path poseFile : poseFiles) {
            JsonObject obj = JsonParser.parseString(Files.readString(poseFile, StandardCharsets.UTF_8)).getAsJsonObject();
            var parsed = net.arna.jcraft.api.pose.PoseModifiers.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE, obj);
            assertTrue(parsed.result().isPresent(), "Pose JSON must parse cleanly: " + posesDir.relativize(poseFile)
                    + (parsed.error().isPresent() ? " (" + parsed.error().get().message() + ")" : ""));
        }

        // 2. star_platinum/humanoid.json must NOT force awkward rightArm splay or half-swing
        String spPoseRaw = Files.readString(posesDir.resolve("star_platinum/humanoid.json"), StandardCharsets.UTF_8);
        assertTrue(!spPoseRaw.contains("\"rightArm\""), "star_platinum/humanoid.json must leave rightArm natural");
        assertTrue(spPoseRaw.contains("\"leftArm\""), "star_platinum/humanoid.json must keep Jotaro leftArm pocket pose");

        // 3. the_world/humanoid.json must guard rightArm/leftArm offsets with RIGHT_ARM_EMPTY/LEFT_ARM_EMPTY
        JsonObject twPose = JsonParser.parseString(
                Files.readString(posesDir.resolve("the_world/humanoid.json"), StandardCharsets.UTF_8)).getAsJsonObject();
        var twGroup = (net.arna.jcraft.api.pose.modifier.PoseModifierGroup) net.arna.jcraft.api.pose.PoseModifiers.CODEC
                .parse(com.mojang.serialization.JsonOps.INSTANCE, twPose).result().orElseThrow();
        assertTrue(twGroup.modifiers().size() == 3, "the_world pose must have 3 top-level modifier groups");
        var notSprintingGroup = (net.arna.jcraft.api.pose.modifier.PoseModifierGroup) twGroup.modifiers().get(2);
        boolean hasDirectArmMod = notSprintingGroup.modifiers().stream()
                .filter(m -> m instanceof net.arna.jcraft.api.pose.modifier.CustomPoseModifier)
                .map(m -> ((net.arna.jcraft.api.pose.modifier.CustomPoseModifier) m).part().partName())
                .anyMatch(name -> name.equals("rightArm") || name.equals("leftArm"));
        assertTrue(!hasDirectArmMod, "the_world USER_NOT_SPRINTING must not modify arms without arm-empty conditions");

        // 4. HumanoidModelMixin guards swings/riding/elytra/swimming and does not reset body angles at TAIL
        try (InputStream in = cl.getResourceAsStream("net/arna/jcraft/mixin/client/HumanoidModelMixin.class")) {
            assertTrue(in != null, "HumanoidModelMixin.class must exist");
            ClassReader cr = new ClassReader(in);
            ClassNode cn = new ClassNode();
            cr.accept(cn, 0);
            var setupMethod = cn.methods.stream()
                    .filter(m -> "jcraft$applyStandAndTimestopLevitationPoses".equals(m.name))
                    .findFirst().orElseThrow();
            boolean callsResetPartAngles = false;
            boolean checksSwingAnimation = false;
            boolean checksIsPassenger = false;
            boolean checksIsTwoHanded = false;
            for (var insn = setupMethod.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                if (insn instanceof org.objectweb.asm.tree.MethodInsnNode mi) {
                    if ("resetPartAngles".equals(mi.name)) callsResetPartAngles = true;
                    if ("isTwoHanded".equals(mi.name)) checksIsTwoHanded = true;
                } else if (insn instanceof org.objectweb.asm.tree.FieldInsnNode fi) {
                    if ("swingAnimation".equals(fi.name)) checksSwingAnimation = true;
                    if ("isPassenger".equals(fi.name)) checksIsPassenger = true;
                }
            }
            assertTrue(!callsResetPartAngles, "HumanoidModelMixin must not call resetPartAngles(body) at TAIL");
            assertTrue(checksSwingAnimation, "HumanoidModelMixin must guard pose application against swingAnimation");
            assertTrue(checksIsPassenger, "HumanoidModelMixin must guard pose application against isPassenger");
            assertTrue(checksIsTwoHanded, "HumanoidModelMixin must guard Time Stop arm pose against two-handed ArmPoses");
        }

        // 5. ModifierCondition checks swinging and two-handed item poses; LevitationPoseModifier checks arm conditions
        try (InputStream in = cl.getResourceAsStream("net/arna/jcraft/api/pose/ModifierCondition.class")) {
            assertTrue(in != null, "ModifierCondition.class must exist");
            ClassReader cr = new ClassReader(in);
            ClassNode cn = new ClassNode();
            cr.accept(cn, 0);
            boolean checksSwinging = cn.methods.stream().anyMatch(m -> {
                for (var insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                    if (insn instanceof org.objectweb.asm.tree.MethodInsnNode mi && "isSwinging".equals(mi.name)) {
                        return true;
                    }
                }
                return false;
            });
            boolean checksCrossbow = cn.methods.stream().anyMatch(m -> {
                for (var insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                    if (insn instanceof org.objectweb.asm.tree.MethodInsnNode mi && "isCharged".equals(mi.name)) {
                        return true;
                    }
                }
                return false;
            });
            assertTrue(checksSwinging, "ModifierCondition must guard arm pose conditions against isSwinging()");
            assertTrue(checksCrossbow, "ModifierCondition must guard arm pose conditions against charged crossbows");
        }
        try (InputStream in = cl.getResourceAsStream("net/arna/jcraft/api/pose/modifier/LevitationPoseModifier.class")) {
            assertTrue(in != null, "LevitationPoseModifier.class must exist");
            ClassReader cr = new ClassReader(in);
            ClassNode cn = new ClassNode();
            cr.accept(cn, 0);
            var applyMethod = cn.methods.stream().filter(m -> "apply".equals(m.name)).findFirst().orElseThrow();
            boolean checksRightArmEmpty = false;
            boolean checksLeftArmEmpty = false;
            for (var insn = applyMethod.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                if (insn instanceof org.objectweb.asm.tree.FieldInsnNode fi) {
                    if ("RIGHT_ARM_EMPTY".equals(fi.name)) checksRightArmEmpty = true;
                    if ("LEFT_ARM_EMPTY".equals(fi.name)) checksLeftArmEmpty = true;
                }
            }
            assertTrue(checksRightArmEmpty, "LevitationPoseModifier must guard rightArm with RIGHT_ARM_EMPTY");
            assertTrue(checksLeftArmEmpty, "LevitationPoseModifier must guard leftArm with LEFT_ARM_EMPTY");
        }
    }

    @Test
    void verifyGameplayAndGameDesignUpgrades() throws Exception {
        ClassLoader cl = JCraft263ValidationTest.class.getClassLoader();

        // 1. Complete EN/PT-BR key parity & presence of Gameplay/Guide/Preset keys
        JsonObject enJson = parseJsonObject(RESOURCES_ROOT.resolve("assets/jcraft/lang/en_us.json"));
        JsonObject ptJson = parseJsonObject(RESOURCES_ROOT.resolve("assets/jcraft/lang/pt_br.json"));
        assertEquals(enJson.size(), ptJson.size(), "en_us.json and pt_br.json must have identical key counts");
        for (String key : enJson.keySet()) {
            assertTrue(ptJson.has(key), "pt_br.json missing translation key: " + key);
        }
        for (String requiredKey : List.of(
                "jcraft.guide.title", "jcraft.guide.tab.moveset", "jcraft.guide.tab.evolutions",
                "jcraft.guide.tab.combat", "jcraft.guide.tab.progression", "jcraft.radial.guide_center",
                "jcraft.radial.open_guide", "jcraft.welcome.guide_hint", "jcraft.about.moves",
                "jcraft.config.presets", "jcraft.config.preset.coop", "jcraft.config.preset.pvp",
                "jcraft.config.preset.chaos", "jcraft.config.open_guide")) {
            assertTrue(enJson.has(requiredKey) && ptJson.has(requiredKey), "Missing required lang key: " + requiredKey);
        }

        // 2. Improved Survival/Co-op balance defaults in compiled JServerConfig.<clinit> bytecode
        try (InputStream in = cl.getResourceAsStream("net/arna/jcraft/common/config/JServerConfig.class")) {
            assertTrue(in != null, "JServerConfig.class must exist");
            ClassReader cr = new ClassReader(in);
            ClassNode cn = new ClassNode();
            cr.accept(cn, 0);
            var clinit = cn.methods.stream().filter(m -> "<clinit>".equals(m.name)).findFirst().orElseThrow();
            Integer prevConst = null;
            Boolean ipsDefault = null, cdcDefault = null, ffDefault = null;
            for (var insn = clinit.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                if (insn.getOpcode() == org.objectweb.asm.Opcodes.ICONST_0) prevConst = 0;
                else if (insn.getOpcode() == org.objectweb.asm.Opcodes.ICONST_1) prevConst = 1;
                if (insn instanceof org.objectweb.asm.tree.FieldInsnNode fi && fi.getOpcode() == org.objectweb.asm.Opcodes.PUTSTATIC) {
                    if ("ENABLE_IPS".equals(fi.name)) ipsDefault = Integer.valueOf(1).equals(prevConst);
                    else if ("SURVIVAL_CDC".equals(fi.name)) cdcDefault = Integer.valueOf(1).equals(prevConst);
                    else if ("ENABLE_FRIENDLY_FIRE".equals(fi.name)) ffDefault = Integer.valueOf(1).equals(prevConst);
                }
            }
            assertEquals(Boolean.TRUE, ipsDefault, "JServerConfig.ENABLE_IPS bytecode default must be true");
            assertEquals(Boolean.TRUE, cdcDefault, "JServerConfig.SURVIVAL_CDC bytecode default must be true");
            assertEquals(Boolean.FALSE, ffDefault, "JServerConfig.ENABLE_FRIENDLY_FIRE bytecode default must be false");
        }

        // 3. DimensionalHopMove implements copyTerrainToAU and no longer has dead fixLightInAU stub
        try (InputStream in = cl.getResourceAsStream("net/arna/jcraft/common/attack/moves/dirtydeedsdonedirtcheap/DimensionalHopMove.class")) {
            assertTrue(in != null, "DimensionalHopMove.class must exist");
            ClassReader cr = new ClassReader(in);
            ClassNode cn = new ClassNode();
            cr.accept(cn, 0);
            assertTrue(cn.methods.stream().anyMatch(m -> "copyTerrainToAU".equals(m.name)),
                    "DimensionalHopMove must define copyTerrainToAU");
            assertTrue(cn.methods.stream().noneMatch(m -> "fixLightInAU".equals(m.name)),
                    "DimensionalHopMove must remove dead fixLightInAU stub");
        }

        // 4. ItemTossProjectile includes log-stripping & durability/drop helpers
        try (InputStream in = cl.getResourceAsStream("net/arna/jcraft/common/entity/projectile/ItemTossProjectile.class")) {
            assertTrue(in != null, "ItemTossProjectile.class must exist");
            ClassReader cr = new ClassReader(in);
            ClassNode cn = new ClassNode();
            cr.accept(cn, 0);
            assertTrue(cn.methods.stream().anyMatch(m -> "getStrippedState".equals(m.name)),
                    "ItemTossProjectile must implement getStrippedState");
            assertTrue(cn.methods.stream().anyMatch(m -> "damageCopyOne".equals(m.name)),
                    "ItemTossProjectile must implement damageCopyOne");
        }

        // 5. StandGuideScreen exists and is wired from JoJoRadialWheelScreen and JCraftConfigScreen
        try (InputStream in = cl.getResourceAsStream("net/arna/jcraft/client/gui/screen/StandGuideScreen.class")) {
            assertTrue(in != null, "StandGuideScreen.class must exist");
        }
        // 6. TWOH & GER (and all other Stands) must no longer hold client-pose POSE fields or ClientPose holders
        for (String removedHolder : List.of(
                "net/arna/jcraft/common/entity/stand/TheWorldOverHeavenEntity$ClientPose.class",
                "net/arna/jcraft/common/entity/stand/GEREntity$ClientPose.class")) {
            assertTrue(cl.getResource(removedHolder) == null, "Legacy POSE holder must be removed from common Stand: " + removedHolder);
        }
        for (String caller : List.of(
                "net/arna/jcraft/client/gui/screen/JoJoRadialWheelScreen.class",
                "net/arna/jcraft/client/gui/screen/JCraftConfigScreen.class")) {
            try (InputStream in = cl.getResourceAsStream(caller)) {
                assertTrue(in != null, caller + " must exist");
                ClassReader cr = new ClassReader(in);
                ClassNode cn = new ClassNode();
                cr.accept(cn, 0);
                boolean opensGuide = cn.methods.stream().anyMatch(m -> {
                    for (var insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                        if (insn instanceof org.objectweb.asm.tree.MethodInsnNode mi
                                && "net/arna/jcraft/client/gui/screen/StandGuideScreen".equals(mi.owner)) {
                            return true;
                        }
                    }
                    return false;
                });
                assertTrue(opensGuide, caller + " must open StandGuideScreen");
            }
        }
    }

    @Test
    void verifyTimeStopOnlyFlightKeybindsAndCleanHud() throws Exception {
        ClassLoader cl = JCraft263ValidationTest.class.getClassLoader();

        // 1. ConditionalFlightHandler only registers GER Flight + Active Time Stop (NO unconditional Stand summon flight)
        try (InputStream in = cl.getResourceAsStream("net/arna/jcraft/api/misc/ConditionalFlightHandler.class")) {
            assertTrue(in != null, "ConditionalFlightHandler.class must exist");
            ClassReader cr = new ClassReader(in);
            ClassNode cn = new ClassNode();
            cr.accept(cn, 0);
            var regMethod = cn.methods.stream()
                    .filter(m -> "registerJCraftConditions".equals(m.name))
                    .findFirst().orElseThrow();
            int addCondCount = 0;
            for (var insn = regMethod.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                if (insn instanceof org.objectweb.asm.tree.MethodInsnNode mi && "addCondition".equals(mi.name)) {
                    addCondCount++;
                }
            }
            assertEquals(2, addCondCount, "ConditionalFlightHandler must register exactly 2 flight conditions (GER flight + active Time Stop)");
            boolean hasRevoke = cn.methods.stream().anyMatch(m -> "revokeStaleFlightIfNotAllowed".equals(m.name));
            assertTrue(hasRevoke, "ConditionalFlightHandler must expose revokeStaleFlightIfNotAllowed");
        }

        // 2. Timestops, JCraft.stopTimestop, JServerEvents.playerJoin and ClientPacketHandler all revoke stale flight
        for (String cls : List.of(
                "net/arna/jcraft/common/tickable/Timestops.class",
                "net/arna/jcraft/JCraft.class",
                "net/arna/jcraft/common/events/JServerEvents.class",
                "net/arna/jcraft/client/net/ClientPacketHandler.class")) {
            try (InputStream in = cl.getResourceAsStream(cls)) {
                assertTrue(in != null, cls + " must exist");
                ClassReader cr = new ClassReader(in);
                ClassNode cn = new ClassNode();
                cr.accept(cn, 0);
                boolean callsRevoke = cn.methods.stream().anyMatch(m -> {
                    for (var insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                        if (insn instanceof org.objectweb.asm.tree.MethodInsnNode mi
                                && "revokeStaleFlightIfNotAllowed".equals(mi.name)) {
                            return true;
                        }
                    }
                    return false;
                });
                assertTrue(callsRevoke, cls + " must call ConditionalFlightHandler.revokeStaleFlightIfNotAllowed");
            }
        }

        // 3. JCraftConfigScreen ignores MC 26.3 KeyMapping.Category.DEBUG chord keys in conflict checks
        try (InputStream in = cl.getResourceAsStream("net/arna/jcraft/client/gui/screen/JCraftConfigScreen.class")) {
            assertTrue(in != null, "JCraftConfigScreen.class must exist");
            ClassReader cr = new ClassReader(in);
            ClassNode cn = new ClassNode();
            cr.accept(cn, 0);
            var ignoreMethod = cn.methods.stream()
                    .filter(m -> "isIgnoredVanillaKey".equals(m.name))
                    .findFirst().orElseThrow();
            boolean referencesDebugCategory = false;
            for (var insn = ignoreMethod.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                if (insn instanceof org.objectweb.asm.tree.FieldInsnNode fi && "DEBUG".equals(fi.name)) {
                    referencesDebugCategory = true;
                }
            }
            assertTrue(referencesDebugCategory, "JCraftConfigScreen.isIgnoredVanillaKey must exclude KeyMapping.Category.DEBUG");
        }

        // 4. Clean Stand Ability Dock icons exist for SPTW, Star Platinum, The World, fallback & universal
        Path iconsRoot = RESOURCES_ROOT.resolve("assets/jcraft/textures/gui/ability_icons");
        for (String standDir : List.of("star_platinum_the_world", "star_platinum", "the_world", "fallback")) {
            for (String icon : List.of("light.png", "heavy.png", "barrage.png", "special1.png", "special2.png", "special3.png", "ult.png", "utility.png")) {
                assertTrue(Files.exists(iconsRoot.resolve(standDir).resolve(icon)),
                        "Missing ability icon texture: " + standDir + "/" + icon);
            }
        }
        for (String uniIcon : List.of("dash.png", "cooldowncancel.png", "combobreaker.png")) {
            assertTrue(Files.exists(iconsRoot.resolve("universal").resolve(uniIcon)),
                    "Missing universal ability icon texture: " + uniIcon);
        }

        // 5. JCraftAbilityHud and JoJoAnimeHudRenderer compile with integrated clean header helper
        try (InputStream in = cl.getResourceAsStream("net/arna/jcraft/client/gui/hud/JoJoAnimeHudRenderer.class")) {
            assertTrue(in != null, "JoJoAnimeHudRenderer.class must exist");
            ClassReader cr = new ClassReader(in);
            ClassNode cn = new ClassNode();
            cr.accept(cn, 0);
            assertTrue(cn.methods.stream().anyMatch(m -> "drawMinimalStandHeader".equals(m.name)),
                    "JoJoAnimeHudRenderer must expose drawMinimalStandHeader");
        }
        try (InputStream in = cl.getResourceAsStream("net/arna/jcraft/client/gui/hud/JCraftAbilityHud.class")) {
            assertTrue(in != null, "JCraftAbilityHud.class must exist");
            ClassReader cr = new ClassReader(in);
            ClassNode cn = new ClassNode();
            cr.accept(cn, 0);
            assertTrue(cn.methods.stream().anyMatch(m -> "renderAbilityTile".equals(m.name)),
                    "JCraftAbilityHud must define renderAbilityTile");
        }
    }

    @Test
    void verifyStandAndSpecMechanicsUpgrades() throws Exception {
        ClassLoader cl = Thread.currentThread().getContextClassLoader();

        // 1. All 36 non-NONE Stand icon folders + silver_chariot_possessed + fallback must have all 8 ability icons
        List<String> expectedIconDirs = List.of(
                "star_platinum", "the_world", "king_crimson", "d4c", "cream", "killer_queen",
                "white_snake", "silver_chariot", "magicians_red", "the_fool", "gold_experience",
                "hierophant_green", "the_sun", "purple_haze", "c_moon", "made_in_heaven",
                "the_world_over_heaven", "killer_queen_bites_the_dust", "gold_experience_requiem",
                "star_platinum_the_world", "purple_haze_distortion", "horus", "cinderella", "osiris",
                "atum", "chariot_requiem", "diver_down", "dragons_dream", "foo_fighters",
                "goo_goo_dolls", "shadow_the_world", "metallica", "the_hand", "mandom",
                "crazy_diamond", "aerosmith", "silver_chariot_possessed", "fallback"
        );
        Path iconsRoot = RESOURCES_ROOT.resolve("assets/jcraft/textures/gui/ability_icons");
        List<String> fullSlots = List.of("light.png", "heavy.png", "barrage.png", "special1.png", "special2.png", "special3.png", "ult.png", "utility.png");
        List<String> mandomSlots = List.of("ult.png", "utility.png");
        for (String standDir : expectedIconDirs) {
            List<String> expectedForStand = "mandom".equals(standDir) ? mandomSlots : fullSlots;
            for (String slot : expectedForStand) {
                Path png = iconsRoot.resolve(standDir).resolve(slot);
                assertTrue(Files.exists(png) && Files.size(png) > 0, "Missing or empty ability icon: " + standDir + "/" + slot);
            }
        }

        // 2. All 35 pose folders (covering 36 non-NONE Stands via SPTW inheriting star_platinum) must parse cleanly
        //    and all newly generated pose JSONs must gate arm edits behind RIGHT_ARM_EMPTY / LEFT_ARM_EMPTY
        List<String> expectedPoseDirs = List.of(
                "star_platinum", "the_world", "king_crimson", "d4c", "cream", "killer_queen",
                "white_snake", "silver_chariot", "magicians_red", "the_fool", "gold_experience",
                "hierophant_green", "the_sun", "purple_haze", "c_moon", "made_in_heaven",
                "the_world_over_heaven", "killer_queen_bites_the_dust", "gold_experience_requiem",
                "purple_haze_distortion", "horus", "cinderella", "osiris", "atum",
                "chariot_requiem", "diver_down", "dragons_dream", "foo_fighters", "goo_goo_dolls",
                "shadow_the_world", "metallica", "the_hand", "mandom", "crazy_diamond", "aerosmith"
        );
        Path posesRoot = RESOURCES_ROOT.resolve("assets/jcraft/poses");
        for (String poseDir : expectedPoseDirs) {
            Path poseFile = posesRoot.resolve(poseDir).resolve("humanoid.json");
            assertTrue(Files.exists(poseFile), "Missing Stand user pose humanoid.json: " + poseDir);
            JsonObject obj = parseJsonObject(poseFile);
            assertTrue(net.arna.jcraft.api.pose.PoseModifiers.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE, obj)
                    .result().isPresent(), "Invalid PoseModifiers JSON for " + poseDir);
            String raw = Files.readString(poseFile, StandardCharsets.UTF_8);
            if (!List.of("the_world", "the_world_over_heaven", "king_crimson", "killer_queen",
                    "killer_queen_bites_the_dust", "gold_experience_requiem", "star_platinum").contains(poseDir)) {
                assertTrue(raw.contains("\"RIGHT_ARM_EMPTY\"") && raw.contains("\"LEFT_ARM_EMPTY\""),
                        "New pose for " + poseDir + " must keep both arms gated by EMPTY conditions");
            }
        }

        // 3. spec_user.animation.json contains both Metallica (mtl.*) and merged Ranger (rgr.*) animations
        JsonObject specAnimRoot = parseJsonObject(RESOURCES_ROOT.resolve("assets/jcraft/animations/spec/spec_user.animation.json"));
        JsonObject specAnims = specAnimRoot.getAsJsonObject("animations");
        for (String animKey : List.of("mtl.brg", "mtl.bsc", "an.pom", "an.slsh", "stw.cntr", "rgr.roll", "rgr.slide", "rgr.whip", "rgr.bash", "rgr.buts")) {
            assertTrue(specAnims.has(animKey), "spec_user.animation.json missing animation key: " + animKey);
        }

        // 4. Bytecode checks: JCraftHudOverlay registered, stealth mixins wired, PredictionMove lifecycle cleanup
        try (InputStream in = cl.getResourceAsStream("net/arna/jcraft/client/gui/hud/JCraftHudOverlay.class")) {
            assertTrue(in != null, "JCraftHudOverlay.class must exist");
            ClassNode cn = new ClassNode();
            new ClassReader(in).accept(cn, 0);
            assertTrue(cn.methods.stream().anyMatch(m -> "init".equals(m.name)), "JCraftHudOverlay must expose init()");
            assertTrue(cn.methods.stream().anyMatch(m -> "render".equals(m.name)), "JCraftHudOverlay must expose render()");
        }
        try (InputStream in = cl.getResourceAsStream("net/arna/jcraft/client/JCraftClient.class")) {
            assertTrue(in != null, "JCraftClient.class must exist");
            ClassNode cn = new ClassNode();
            new ClassReader(in).accept(cn, 0);
            boolean registersOverlay = cn.methods.stream().anyMatch(m -> {
                for (var insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                    if (insn instanceof org.objectweb.asm.tree.MethodInsnNode mi
                            && mi.owner.endsWith("JCraftHudOverlay") && "init".equals(mi.name)) {
                        return true;
                    }
                }
                return false;
            });
            assertTrue(registersOverlay, "JCraftClient must call JCraftHudOverlay.init()");
        }
        try (InputStream in = cl.getResourceAsStream("net/arna/jcraft/mixin/client/LevelExtractorMixin.class")) {
            assertTrue(in != null, "LevelExtractorMixin.class must exist");
            ClassNode cn = new ClassNode();
            new ClassReader(in).accept(cn, 0);
            assertTrue(cn.methods.stream().anyMatch(m -> "jcraft$hideStealthEntities".equals(m.name)),
                    "LevelExtractorMixin must inject jcraft$hideStealthEntities");
        }
        try (InputStream in = cl.getResourceAsStream("net/arna/jcraft/mixin/client/GameRendererMixin.class")) {
            assertTrue(in != null, "GameRendererMixin.class must exist");
            ClassNode cn = new ClassNode();
            new ClassReader(in).accept(cn, 0);
            assertTrue(cn.methods.stream().anyMatch(m -> "jcraft$hideFirstPersonHandWhenStealthedOrPiloting".equals(m.name)),
                    "GameRendererMixin must inject jcraft$hideFirstPersonHandWhenStealthedOrPiloting");
        }
        try (InputStream in = cl.getResourceAsStream("net/arna/jcraft/common/attack/moves/kingcrimson/PredictionMove.class")) {
            assertTrue(in != null, "PredictionMove.class must exist");
            ClassNode cn = new ClassNode();
            new ClassReader(in).accept(cn, 0);
            assertTrue(cn.methods.stream().anyMatch(m -> "onCancel".equals(m.name)), "PredictionMove must override onCancel");
            assertTrue(cn.methods.stream().anyMatch(m -> "onDeactivate".equals(m.name)), "PredictionMove must override onDeactivate");
        }

        // 5. Gauge i18n keys parity between en_us.json and pt_br.json
        JsonObject enUs = parseJsonObject(RESOURCES_ROOT.resolve("assets/jcraft/lang/en_us.json"));
        JsonObject ptBr = parseJsonObject(RESOURCES_ROOT.resolve("assets/jcraft/lang/pt_br.json"));
        assertEquals(enUs.keySet(), ptBr.keySet(), "en_us.json and pt_br.json keys must stay 100% in parity");
        for (String key : List.of("jcraft.hud.gauge.iron", "jcraft.hud.gauge.overheat", "jcraft.hud.gauge.obedience",
                "jcraft.hud.gauge.speedometer", "jcraft.hud.gauge.marker", "jcraft.hud.gauge.bloodlust",
                "jcraft.hud.gauge.focus", "jcraft.hud.phd.mode.harming", "jcraft.hud.phd.mode.nullifying",
                "jcraft.hud.phd.mode.debilitating")) {
            assertTrue(enUs.has(key) && ptBr.has(key), "Missing HUD gauge localization key: " + key);
        }
    }

    @Test
    void verifyReverseEngineeringFixesAllFourBatches() throws Exception {
        ClassLoader cl = Thread.currentThread().getContextClassLoader();

        // Lote 1: Equipment textures exist, duplicate player_animation/ removed, HamonWaveEntity has no ClientLevel ref
        for (String eq : List.of("cinderella_mask.png", "stone_mask.png", "red_hat.png")) {
            Path p = RESOURCES_ROOT.resolve("assets/jcraft/textures/entity/equipment/humanoid/" + eq);
            assertTrue(Files.exists(p) && Files.size(p) > 0, "Missing MC 26.3 equipment texture: " + eq);
        }
        assertTrue(!Files.exists(RESOURCES_ROOT.resolve("assets/jcraft/player_animation")),
                "Duplicate assets/jcraft/player_animation/ folder must remain deleted");

        try (InputStream in = cl.getResourceAsStream("net/arna/jcraft/common/entity/projectile/HamonWaveEntity.class")) {
            assertTrue(in != null, "HamonWaveEntity.class must exist");
            ClassNode cn = new ClassNode();
            new ClassReader(in).accept(cn, 0);
            boolean leaksClientLevel = cn.methods.stream().anyMatch(m -> {
                for (var insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                    if (insn instanceof org.objectweb.asm.tree.TypeInsnNode ti && ti.desc.contains("ClientLevel")) return true;
                    if (insn instanceof org.objectweb.asm.tree.MethodInsnNode mi && mi.owner.contains("ClientLevel")) return true;
                }
                return false;
            });
            assertTrue(!leaksClientLevel, "HamonWaveEntity must not reference ClientLevel on dedicated servers");
        }

        // Lote 1: MIH TimeAccelStatePacket calls JUtils.setDayTime (no empty lambda)
        try (InputStream in = cl.getResourceAsStream("net/arna/jcraft/common/network/s2c/TimeAccelStatePacket.class")) {
            assertTrue(in != null, "TimeAccelStatePacket.class must exist");
            ClassNode cn = new ClassNode();
            new ClassReader(in).accept(cn, 0);
            boolean callsSetDayTime = cn.methods.stream().anyMatch(m -> {
                for (var insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                    if (insn instanceof org.objectweb.asm.tree.MethodInsnNode mi && "setDayTime".equals(mi.name)) return true;
                }
                return false;
            });
            assertTrue(callsSetDayTime, "TimeAccelStatePacket must invoke JUtils.setDayTime");
        }

        // Lote 2: FeatureRenderers extend RenderLayer, world effects + Time Stop mixins present
        for (String feat : List.of(
                "net/arna/jcraft/client/renderer/features/ArmoredMoveFeatureRenderer.class",
                "net/arna/jcraft/client/renderer/features/StuckKnivesFeatureRenderer.class",
                "net/arna/jcraft/client/renderer/features/HamonParticlesFeatureRenderer.class")) {
            try (InputStream in = cl.getResourceAsStream(feat)) {
                assertTrue(in != null, feat + " must exist");
                ClassNode cn = new ClassNode();
                new ClassReader(in).accept(cn, 0);
                assertTrue(cn.superName.endsWith("RenderLayer"), feat + " must extend MC 26.3 RenderLayer");
            }
        }
        for (String mixinCls : List.of(
                "net/arna/jcraft/mixin/client/AvatarRendererMixin.class",
                "net/arna/jcraft/mixin/client/AzurelibTimestopMixin.class",
                "net/arna/jcraft/mixin/client/ParticleGroupMixin.class",
                "net/arna/jcraft/mixin/client/LivingEntityRendererMixin.class")) {
            assertTrue(cl.getResource(mixinCls) != null, "New 26.3 mixin class must exist: " + mixinCls);
        }

        // Lote 3 & 4: AllStandsRuntimeDiagnostic + Gravity physics hooks in EntityMixin & CameraMixin
        assertTrue(cl.getResource("net/arna/jcraft/common/debug/AllStandsRuntimeDiagnostic.class") != null,
                "AllStandsRuntimeDiagnostic must compile cleanly");
        try (InputStream in = cl.getResourceAsStream("net/arna/jcraft/mixin/EntityMixin.class")) {
            ClassNode cn = new ClassNode();
            new ClassReader(in).accept(cn, 0);
            assertTrue(cn.methods.stream().anyMatch(m -> "jcraft$rotateGravityBoundingBox".equals(m.name)),
                    "EntityMixin must apply directional gravity bounding box");
            assertTrue(cn.methods.stream().anyMatch(m -> "jcraft$transformMoveToWorldGravity".equals(m.name)),
                    "EntityMixin must transform movement to world gravity");
        }
        try (InputStream in = cl.getResourceAsStream("net/arna/jcraft/mixin/client/CameraMixin.class")) {
            ClassNode cn = new ClassNode();
            new ClassReader(in).accept(cn, 0);
            assertTrue(cn.methods.stream().anyMatch(m -> "jcraft$applyGravityCameraRotation".equals(m.name)),
                    "CameraMixin must rotate camera quaternion for C-Moon gravity");
        }

        // Lote 5 (Client Visual + Directional Gravity Completion)
        for (String extraCls : List.of(
                "net/arna/jcraft/mixin/ServerGamePacketListenerImplMixin.class",
                "net/arna/jcraft/client/debug/ClientVisualDiagnostic.class")) {
            assertTrue(cl.getResource(extraCls) != null, "Class must exist: " + extraCls);
        }
        assertTrue(!net.arna.jcraft.client.JClientConfig.getInstance().isDisableMihAfterimages(),
                "MIH afterimages should be enabled by default");
    }

    private static boolean hasClientEnvironmentAnnotation(List<AnnotationNode> annotations) {
        if (annotations == null) return false;
        for (AnnotationNode an : annotations) {
            if ("Lnet/fabricmc/api/Environment;".equals(an.desc) && an.values != null) {
                for (int i = 0; i + 1 < an.values.size(); i += 2) {
                    if ("value".equals(an.values.get(i)) && an.values.get(i + 1) instanceof String[] arr
                            && arr.length == 2 && "CLIENT".equals(arr[1])) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static String findForbiddenClientPrefix(String ref, List<String> forbiddenPrefixes) {
        if (ref == null) return null;
        for (String prefix : forbiddenPrefixes) {
            if (ref.contains(prefix)) {
                return prefix;
            }
        }
        return null;
    }

    @Test
    void verifyDedicatedServerIsolation() throws Exception {
        Path classesRoot = Path.of("build/classes/java/main");
        Path modRoot = classesRoot.resolve("net/arna/jcraft");
        assertTrue(Files.isDirectory(modRoot), "Compiled classes root must exist: " + modRoot);

        List<String> forbiddenPrefixes = List.of(
                "net/minecraft/client/",
                "net/arna/jcraft/client/",
                "net/arna/jcraft/fabric/client/",
                "net/arna/jcraft/mixin/client/",
                "net/arna/jcraft/api/pose/",
                "com/mojang/blaze3d/",
                "com/mojang/renderpearl/",
                "org/lwjgl/",
                "dev/architectury/event/events/client/",
                "dev/architectury/registry/client/",
                "net/fabricmc/fabric/api/client/",
                "mod/azure/azurelib/util/client/",
                "mod/azure/azurelib/render/"
        );

        // Verify common particle options exist in common.particle (zero client dependency)
        ClassLoader cl = Thread.currentThread().getContextClassLoader();
        for (String particleCls : List.of(
                "net/arna/jcraft/common/particle/BreathParticleOptions.class",
                "net/arna/jcraft/common/particle/LockOnParticleOptions.class",
                "net/arna/jcraft/common/particle/MoshParticleOptions.class")) {
            assertTrue(cl.getResource(particleCls) != null, "Common particle options class must exist: " + particleCls);
        }

        List<String> violations = new ArrayList<>();
        int scannedNonClientClasses = 0;
        int verifiedClientOnlyPoseClasses = 0;

        try (Stream<Path> walk = Files.walk(modRoot)) {
            List<Path> classFiles = walk
                    .filter(Files::isRegularFile)
                    .filter(p -> p.toString().endsWith(".class"))
                    .sorted()
                    .toList();

            for (Path cf : classFiles) {
                String rel = classesRoot.relativize(cf).toString().replace('\\', '/');
                if (rel.startsWith("net/arna/jcraft/client/")
                        || rel.startsWith("net/arna/jcraft/fabric/client/")
                        || rel.startsWith("net/arna/jcraft/mixin/client/")) {
                    continue;
                }

                ClassNode cn = new ClassNode();
                try (InputStream in = Files.newInputStream(cf)) {
                    new ClassReader(in).accept(cn, 0);
                }

                boolean classClientOnly = hasClientEnvironmentAnnotation(cn.visibleAnnotations)
                        || hasClientEnvironmentAnnotation(cn.invisibleAnnotations);

                if (rel.startsWith("net/arna/jcraft/api/pose/")) {
                    // Anonymous/inner classes of client-only pose API inherit outer boundary
                    boolean isInner = rel.contains("$");
                    if (!isInner) {
                        assertTrue(classClientOnly, "Client-only pose API class must be annotated @Environment(EnvType.CLIENT): " + rel);
                        verifiedClientOnlyPoseClasses++;
                    }
                    continue;
                }

                if (classClientOnly) {
                    continue;
                }

                scannedNonClientClasses++;

                String bad;
                if ((bad = findForbiddenClientPrefix(cn.superName, forbiddenPrefixes)) != null) {
                    violations.add(rel + " superName -> " + cn.superName + " (" + bad + ")");
                }
                for (String iface : cn.interfaces) {
                    if ((bad = findForbiddenClientPrefix(iface, forbiddenPrefixes)) != null) {
                        violations.add(rel + " interface -> " + iface + " (" + bad + ")");
                    }
                }
                for (var field : cn.fields) {
                    if (hasClientEnvironmentAnnotation(field.visibleAnnotations)
                            || hasClientEnvironmentAnnotation(field.invisibleAnnotations)) {
                        continue;
                    }
                    if ((bad = findForbiddenClientPrefix(field.desc, forbiddenPrefixes)) != null) {
                        violations.add(rel + " field " + field.name + " -> " + field.desc + " (" + bad + ")");
                    }
                }
                for (var method : cn.methods) {
                    if (hasClientEnvironmentAnnotation(method.visibleAnnotations)
                            || hasClientEnvironmentAnnotation(method.invisibleAnnotations)) {
                        continue;
                    }
                    if ((bad = findForbiddenClientPrefix(method.desc, forbiddenPrefixes)) != null) {
                        violations.add(rel + " method " + method.name + " desc -> " + method.desc + " (" + bad + ")");
                    }
                    for (var insn = method.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                        if (insn instanceof org.objectweb.asm.tree.MethodInsnNode mi) {
                            if ((bad = findForbiddenClientPrefix(mi.owner, forbiddenPrefixes)) != null
                                    || (bad = findForbiddenClientPrefix(mi.desc, forbiddenPrefixes)) != null) {
                                violations.add(rel + "#" + method.name + " calls " + mi.owner + "." + mi.name + mi.desc + " (" + bad + ")");
                            }
                        } else if (insn instanceof org.objectweb.asm.tree.FieldInsnNode fi) {
                            if ((bad = findForbiddenClientPrefix(fi.owner, forbiddenPrefixes)) != null
                                    || (bad = findForbiddenClientPrefix(fi.desc, forbiddenPrefixes)) != null) {
                                violations.add(rel + "#" + method.name + " accesses " + fi.owner + "." + fi.name + " (" + bad + ")");
                            }
                        } else if (insn instanceof org.objectweb.asm.tree.TypeInsnNode ti) {
                            if ((bad = findForbiddenClientPrefix(ti.desc, forbiddenPrefixes)) != null) {
                                violations.add(rel + "#" + method.name + " type " + ti.desc + " (" + bad + ")");
                            }
                        } else if (insn instanceof org.objectweb.asm.tree.InvokeDynamicInsnNode indy) {
                            if ((bad = findForbiddenClientPrefix(indy.desc, forbiddenPrefixes)) != null) {
                                violations.add(rel + "#" + method.name + " indy " + indy.desc + " (" + bad + ")");
                            }
                            if (indy.bsmArgs != null) {
                                for (Object arg : indy.bsmArgs) {
                                    String s = arg != null ? arg.toString() : null;
                                    if ((bad = findForbiddenClientPrefix(s, forbiddenPrefixes)) != null) {
                                        violations.add(rel + "#" + method.name + " indy arg " + s + " (" + bad + ")");
                                    }
                                }
                            }
                        } else if (insn instanceof org.objectweb.asm.tree.LdcInsnNode ldc && ldc.cst instanceof Type t) {
                            if ((bad = findForbiddenClientPrefix(t.getDescriptor(), forbiddenPrefixes)) != null) {
                                violations.add(rel + "#" + method.name + " ldc " + t.getDescriptor() + " (" + bad + ")");
                            }
                        }
                    }
                }
            }
        }

        assertTrue(verifiedClientOnlyPoseClasses >= 10,
                "Expected at least 10 @Environment(EnvType.CLIENT) api.pose classes, found " + verifiedClientOnlyPoseClasses);
        assertTrue(scannedNonClientClasses >= 700,
                "Expected at least 700 non-client classes scanned, found " + scannedNonClientClasses);
        assertTrue(violations.isEmpty(),
                "Dedicated-server isolation violations (" + violations.size() + "): "
                        + String.join("; ", violations.stream().limit(15).toList()));
    }

    @Test
    void verifyVisualPresentationAndFinalArt() throws Exception {
        ClassLoader cl = Thread.currentThread().getContextClassLoader();

        // 1. SkyRendererMixin + SkyBoxManager + te_sky.png texture
        try (InputStream in = cl.getResourceAsStream("net/arna/jcraft/mixin/client/SkyRendererMixin.class")) {
            assertTrue(in != null, "SkyRendererMixin.class must exist");
            ClassNode cn = new ClassNode();
            new ClassReader(in).accept(cn, 0);
            assertTrue(cn.methods.stream().anyMatch(m -> "jcraft$renderTimeEraseSkyBox".equals(m.name)),
                    "SkyRendererMixin must inject Time Erase skybox renderer");
            assertTrue(cn.methods.stream().anyMatch(m -> "jcraft$renderMihCelestialTrails".equals(m.name)),
                    "SkyRendererMixin must inject MIH celestial star-trail renderer");
        }
        try (InputStream in = cl.getResourceAsStream("net/arna/jcraft/client/rendering/skybox/SkyBoxManager.class")) {
            assertTrue(in != null, "SkyBoxManager.class must exist");
            ClassNode cn = new ClassNode();
            new ClassReader(in).accept(cn, 0);
            assertTrue(cn.methods.stream().anyMatch(m -> "isTimeEraseSkyActive".equals(m.name)),
                    "SkyBoxManager must expose isTimeEraseSkyActive");
            assertTrue(cn.methods.stream().anyMatch(m -> "isTimeAccelSkyActive".equals(m.name)),
                    "SkyBoxManager must expose isTimeAccelSkyActive");
        }
        Path teSky = RESOURCES_ROOT.resolve("assets/jcraft/textures/environment/te_sky.png");
        assertTrue(Files.exists(teSky) && Files.size(teSky) > 10_000L, "Time Erase sky texture te_sky.png must exist");

        // 2. SpecUserRenderer includes SpecUserArmorLayer; AbstractRenderLayer.setDefaultGlow sets packedOverlay properly
        assertTrue(cl.getResource("net/arna/jcraft/client/renderer/entity/npc/SpecUserRenderer$SpecUserArmorLayer.class") != null,
                "SpecUserRenderer$SpecUserArmorLayer must exist for SpecUserMob armor rendering");
        try (InputStream in = cl.getResourceAsStream("net/arna/jcraft/client/renderer/entity/layer/AbstractRenderLayer.class")) {
            assertTrue(in != null, "AbstractRenderLayer.class must exist");
            ClassNode cn = new ClassNode();
            new ClassReader(in).accept(cn, 0);
            var mGlow = cn.methods.stream().filter(m -> "setDefaultGlow".equals(m.name)).findFirst().orElseThrow();
            boolean callsSetOverlay = false;
            int callsSetLight = 0;
            for (var insn = mGlow.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                if (insn instanceof org.objectweb.asm.tree.MethodInsnNode mi) {
                    if ("setPackedOverlay".equals(mi.name)) callsSetOverlay = true;
                    if ("setPackedLight".equals(mi.name)) callsSetLight++;
                }
            }
            assertTrue(callsSetOverlay, "AbstractRenderLayer.setDefaultGlow must call setPackedOverlay");
            assertEquals(1, callsSetLight, "AbstractRenderLayer.setDefaultGlow must call setPackedLight exactly once");
        }

        // 3. TheSunRenderer & SunGlowLayer use emissive translucent & additive eyes passes
        try (InputStream in = cl.getResourceAsStream("net/arna/jcraft/client/renderer/entity/layer/SunGlowLayer.class")) {
            assertTrue(in != null, "SunGlowLayer.class must exist");
            ClassNode cn = new ClassNode();
            new ClassReader(in).accept(cn, 0);
            var mRender = cn.methods.stream().filter(m -> "render".equals(m.name)).findFirst().orElseThrow();
            int reRenderCalls = 0;
            for (var insn = mRender.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                if (insn instanceof org.objectweb.asm.tree.MethodInsnNode mi && "reRender".equals(mi.name)) {
                    reRenderCalls++;
                }
            }
            assertTrue(reRenderCalls >= 2, "SunGlowLayer must perform dual-pass core + corona emissive render");
        }

        // 4. All 88 final-art icons (11 Stands x 8 slots) are valid 18x18 RGBA PNGs and unique per Stand
        Path iconsRoot = RESOURCES_ROOT.resolve("assets/jcraft/textures/gui/ability_icons");
        List<String> artStands = List.of(
                "the_sun", "silver_chariot_possessed", "crazy_diamond", "chariot_requiem", "diver_down",
                "cinderella", "osiris", "atum", "dragons_dream", "foo_fighters", "goo_goo_dolls");
        List<String> artSlots = List.of("light", "heavy", "barrage", "special1", "special2", "special3", "ult", "utility");
        for (String st : artStands) {
            Set<String> standHashes = new HashSet<>();
            for (String slot : artSlots) {
                Path p = iconsRoot.resolve(st).resolve(slot + ".png");
                var img = javax.imageio.ImageIO.read(p.toFile());
                assertTrue(img != null && img.getWidth() == 18 && img.getHeight() == 18,
                        "Final art icon must be 18x18: " + st + "/" + slot);
                int opaque = 0;
                for (int y = 0; y < 18; y++) {
                    for (int x = 0; x < 18; x++) {
                        if (((img.getRGB(x, y) >>> 24) & 0xFF) > 128) opaque++;
                    }
                }
                assertTrue(opaque >= 40, "Final art icon must contain real pixel art: " + st + "/" + slot + " (opaque=" + opaque + ")");
                standHashes.add(Arrays.toString(Files.readAllBytes(p)));
            }
            assertEquals(8, standHashes.size(), "All 8 ability icons must be distinct for Stand: " + st);
        }

        // 5. All 3 humanoid equipment mask/hat textures are 64x32 PNGs with multi-color front-face detail
        Path eqRoot = RESOURCES_ROOT.resolve("assets/jcraft/textures/entity/equipment/humanoid");
        for (String eq : List.of("stone_mask.png", "red_hat.png", "cinderella_mask.png")) {
            var img = javax.imageio.ImageIO.read(eqRoot.resolve(eq).toFile());
            assertTrue(img != null && img.getWidth() == 64 && img.getHeight() == 32,
                    "Equipment texture must be 64x32: " + eq);
            Set<Integer> frontColors = new HashSet<>();
            for (int y = 8; y < 16; y++) {
                for (int x = 8; x < 16; x++) {
                    int argb = img.getRGB(x, y);
                    if (((argb >>> 24) & 0xFF) > 0) frontColors.add(argb);
                }
            }
            assertTrue(frontColors.size() >= 4, "Equipment texture front face must have multi-tone pixel art: " + eq + " (" + frontColors.size() + " colors)");
        }

        // 6. All 28 newly refined Stand user pose JSONs must be distinct from one another
        List<String> refinedPoses = List.of(
                "crazy_diamond", "gold_experience", "silver_chariot", "d4c", "made_in_heaven", "c_moon",
                "white_snake", "hierophant_green", "magicians_red", "cream", "metallica", "the_hand",
                "purple_haze", "purple_haze_distortion", "aerosmith", "mandom", "shadow_the_world",
                "the_fool", "horus", "the_sun", "chariot_requiem", "diver_down", "foo_fighters",
                "cinderella", "osiris", "atum", "dragons_dream", "goo_goo_dolls");
        Set<String> poseContents = new HashSet<>();
        Path posesRoot = RESOURCES_ROOT.resolve("assets/jcraft/poses");
        for (String pName : refinedPoses) {
            poseContents.add(Files.readString(posesRoot.resolve(pName).resolve("humanoid.json"), StandardCharsets.UTF_8));
        }
        assertEquals(28, poseContents.size(), "All 28 refined Stand user poses must have distinct silhouettes");
    }

    @Test
    void verifyCombatAndGameFeelUpgrades() throws Exception {
        ClassLoader cl = Thread.currentThread().getContextClassLoader();

        // 1. Safe Micro-Hitstop curve (light/barrage = 0, heavy/ult = 1..4) & JServerConfig.ENABLE_HITSTOP
        assertEquals(0, net.arna.jcraft.api.Attacks.computeHitstopTicks(0.0f), "0 damage hitstop must be 0");
        assertEquals(0, net.arna.jcraft.api.Attacks.computeHitstopTicks(2.5f), "Barrage hitstop must be 0");
        assertEquals(0, net.arna.jcraft.api.Attacks.computeHitstopTicks(5.9f), "Sub-threshold hitstop must be 0");
        assertEquals(1, net.arna.jcraft.api.Attacks.computeHitstopTicks(6.0f), "Heavy threshold hitstop must be 1");
        assertEquals(2, net.arna.jcraft.api.Attacks.computeHitstopTicks(9.0f), "Medium-heavy hitstop must be 2");
        assertEquals(3, net.arna.jcraft.api.Attacks.computeHitstopTicks(13.5f), "Strong heavy hitstop must be 3");
        assertEquals(4, net.arna.jcraft.api.Attacks.computeHitstopTicks(18.0f), "Ultimate hitstop must be 4");
        assertEquals(4, net.arna.jcraft.api.Attacks.computeHitstopTicks(50.0f), "Hitstop must clamp at 4 ticks max");

        try (InputStream in = cl.getResourceAsStream("net/arna/jcraft/common/config/JServerConfig.class")) {
            assertTrue(in != null, "JServerConfig.class must exist");
            ClassNode cn = new ClassNode();
            new ClassReader(in).accept(cn, 0);
            assertTrue(cn.fields.stream().anyMatch(f -> "ENABLE_HITSTOP".equals(f.name)),
                    "JServerConfig must expose ENABLE_HITSTOP");
        }
        JsonObject enJson = parseJsonObject(RESOURCES_ROOT.resolve("assets/jcraft/lang/en_us.json"));
        JsonObject ptJson = parseJsonObject(RESOURCES_ROOT.resolve("assets/jcraft/lang/pt_br.json"));
        for (String key : List.of("jcraft.serverconfig.option.enable_hitstop", "jcraft.serverconfig.option.enable_hitstop.tooltip")) {
            assertTrue(enJson.has(key) && ptJson.has(key), "EN/PT-BR translations must define " + key);
        }

        // 2. Deterministic Hamon combo move-step tracking (no fixed 5-second window hack)
        assertEquals(6, net.arna.jcraft.api.component.living.CommonHamonComponent.HamonMoveStep.values().length,
                "HamonMoveStep must define all 6 combo states");
        try (InputStream in = cl.getResourceAsStream("net/arna/jcraft/api/Attacks.class")) {
            assertTrue(in != null, "Attacks.class must exist");
            ClassNode cn = new ClassNode();
            new ClassReader(in).accept(cn, 0);
            boolean usesLastHamonMove = cn.methods.stream().anyMatch(m -> {
                for (var insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                    if (insn instanceof org.objectweb.asm.tree.MethodInsnNode mi && "getLastHamonMove".equals(mi.name)) {
                        return true;
                    }
                }
                return false;
            });
            assertTrue(usesLastHamonMove, "Attacks must check CommonHamonComponent.getLastHamonMove() for Hamon combos");
        }

        // 3. Context-aware neutral AI & collider obstacle detection in IAttacker
        try (InputStream in = cl.getResourceAsStream("net/arna/jcraft/api/attack/IAttacker.class")) {
            assertTrue(in != null, "IAttacker.class must exist");
            ClassNode cn = new ClassNode();
            new ClassReader(in).accept(cn, 0);
            assertTrue(cn.methods.stream().anyMatch(m -> "chooseNeutralState".equals(m.name)),
                    "IAttacker must expose context-aware chooseNeutralState");
            assertTrue(cn.methods.stream().anyMatch(m -> "isPathBlockedByBreakableObstacle".equals(m.name)),
                    "IAttacker must expose isPathBlockedByBreakableObstacle for fences/glass");
        }

        // 4. StandEntity uses clean transient Attributes.ATTACK_SPEED modifier instead of Mining Fatigue
        try (InputStream in = cl.getResourceAsStream("net/arna/jcraft/api/stand/StandEntity.class")) {
            assertTrue(in != null, "StandEntity.class must exist");
            ClassNode cn = new ClassNode();
            new ClassReader(in).accept(cn, 0);
            assertTrue(cn.fields.stream().anyMatch(f -> "STAND_ATTACK_SPEED_MODIFIER_ID".equals(f.name)),
                    "StandEntity must define STAND_ATTACK_SPEED_MODIFIER_ID");
            assertTrue(cn.methods.stream().anyMatch(m -> "updateUserAttackSpeedPenalty".equals(m.name)),
                    "StandEntity must define updateUserAttackSpeedPenalty");
        }

        // 5. Smooth cubic ease-out resync math for TimeAccelStatePacket
        assertEquals(1000L, net.arna.jcraft.common.network.s2c.TimeAccelStatePacket.interpolateSmoothDayTime(1000L, 2000L, 0.0f),
                "TimeAccel smooth sync at progress 0.0 must equal startDayTime");
        assertEquals(1875L, net.arna.jcraft.common.network.s2c.TimeAccelStatePacket.interpolateSmoothDayTime(1000L, 2000L, 0.5f),
                "TimeAccel smooth sync at progress 0.5 must follow cubic ease-out (0.875)");
        assertEquals(2000L, net.arna.jcraft.common.network.s2c.TimeAccelStatePacket.interpolateSmoothDayTime(1000L, 2000L, 1.0f),
                "TimeAccel smooth sync at progress 1.0 must reach exact server dayTime");
    }

    @Test
    void verifyContentAndBalanceUpgrades() throws Exception {
        ClassLoader cl = Thread.currentThread().getContextClassLoader();

        // 1. Crazy Diamond obtainable, complete 9-slot moveset, and valid Bedrock animations
        JsonObject cdStand = parseJsonObject(RESOURCES_ROOT.resolve("data/jcraft/stands/crazy_diamond.json"));
        assertTrue(!cdStand.has("obtainable") || cdStand.get("obtainable").getAsBoolean(),
                "crazy_diamond.json must be obtainable");
        assertEquals(1, cdStand.getAsJsonObject("info").getAsJsonArray("skin_names").size(),
                "Crazy Diamond must declare 1 extra skin matching skin1.png");
        List<Path> cdMoves = collectJsonFiles(RESOURCES_ROOT.resolve("data/jcraft/movesets/stand/crazy_diamond/default"));
        assertEquals(9, cdMoves.size(), "Crazy Diamond must have all 9 moveset slot JSONs");
        JsonObject cdAnims = parseJsonObject(RESOURCES_ROOT.resolve("assets/jcraft/animations/crazy_diamond.animation.json"))
                .getAsJsonObject("animations");
        for (String clip : List.of("idle", "summon", "block", "light", "light_followup", "uppercut",
                "heavy", "barrage", "heal", "wall_breaker", "bearing_snap", "rage", "jump", "itemthrow_charge", "itemthrow")) {
            assertTrue(cdAnims.has(clip), "crazy_diamond.animation.json missing clip: " + clip);
        }

        // 2. Chariot Requiem obtainable evolution + Silver Chariot -> Chariot Requiem evolution JSON + MoveTypes + animations
        JsonObject crStand = parseJsonObject(RESOURCES_ROOT.resolve("data/jcraft/stands/chariot_requiem.json"));
        assertTrue(!crStand.has("obtainable") || crStand.get("obtainable").getAsBoolean(),
                "chariot_requiem.json must be obtainable");
        assertTrue(crStand.has("evolution") && crStand.get("evolution").getAsBoolean(),
                "chariot_requiem.json must be marked as an evolution");
        JsonObject scrEvo = parseJsonObject(RESOURCES_ROOT.resolve("data/jcraft/evolutions/silver_chariot_to_chariot_requiem.json"));
        assertEquals("jcraft:requiem_arrow", scrEvo.get("item").getAsString(), "SCR evolution item");
        assertEquals("jcraft:silver_chariot", scrEvo.get("stand").getAsString(), "SCR base stand");
        assertEquals("jcraft:chariot_requiem", scrEvo.get("target").getAsString(), "SCR target stand");

        List<Path> crMoves = collectJsonFiles(RESOURCES_ROOT.resolve("data/jcraft/movesets/stand/chariot_requiem/default"));
        assertEquals(9, crMoves.size(), "Chariot Requiem must have all 9 moveset slot JSONs");
        assertTrue(cl.getResource("net/arna/jcraft/common/attack/moves/chariotrequiem/RequiemCounterAttack.class") != null,
                "RequiemCounterAttack must exist");
        assertTrue(cl.getResource("net/arna/jcraft/common/attack/moves/chariotrequiem/SoulSwapAttack.class") != null,
                "SoulSwapAttack must exist");
        JsonObject crAnims = parseJsonObject(RESOURCES_ROOT.resolve("assets/jcraft/animations/chariot_requiem.animation.json"))
                .getAsJsonObject("animations");
        for (String clip : List.of("idle", "summon", "block", "light", "light_followup", "heavy", "barrage",
                "somnolence", "soul_swap", "counter", "counter_miss", "dominion", "shadow_step", "itemthrow_charge", "itemthrow")) {
            assertTrue(crAnims.has(clip), "chariot_requiem.animation.json missing clip: " + clip);
        }

        // 3. Exposed JServerConfig options + full GravityChangerConfig unification + EN/PT-BR translations
        List<String> newConfigFields = List.of(
                "CMOON_UTIL_DURATION", "CMOON_ULT_RANGE", "UNIVERSAL_ABILITIES", "SPTW_IGNITE_CAMPFIRES",
                "SHA_SEARCH_RADIUS", "MIH_ACCELERATE_TICKS", "USE_FOOLISH_SAND",
                "RESET_GRAVITY_ON_RESPAWN", "VOID_DAMAGE_ABOVE_WORLD"
        );
        try (InputStream in = cl.getResourceAsStream("net/arna/jcraft/common/config/JServerConfig.class")) {
            assertTrue(in != null, "JServerConfig.class must exist");
            ClassNode cn = new ClassNode();
            new ClassReader(in).accept(cn, 0);
            for (String field : newConfigFields) {
                assertTrue(cn.fields.stream().anyMatch(f -> field.equals(f.name)),
                        "JServerConfig must expose option field: " + field);
            }
        }
        JsonObject enJson = parseJsonObject(RESOURCES_ROOT.resolve("assets/jcraft/lang/en_us.json"));
        JsonObject ptJson = parseJsonObject(RESOURCES_ROOT.resolve("assets/jcraft/lang/pt_br.json"));
        for (String opt : List.of("cmoon_util_duration", "cmoon_ult_range", "universal_abilities",
                "sptw_ignite_campfires", "sha_search_radius", "mih_accelerate_ticks", "use_foolish_sand",
                "reset_gravity_on_respawn", "void_damage_above_world")) {
            String key = "jcraft.serverconfig.option." + opt;
            assertTrue(enJson.has(key) && ptJson.has(key), "EN/PT-BR missing option name: " + key);
            assertTrue(enJson.has(key + ".tooltip") && ptJson.has(key + ".tooltip"), "EN/PT-BR missing option tooltip: " + key + ".tooltip");
        }
        // Verify GravityChangerConfig unification sync in JServerConfig.syncGravityConfig() bytecode (live test runs in AllStandsRuntimeDiagnostic)
        try (InputStream in = cl.getResourceAsStream("net/arna/jcraft/common/config/JServerConfig.class")) {
            assertTrue(in != null, "JServerConfig.class must exist for syncGravityConfig verification");
            ClassNode cn = new ClassNode();
            new ClassReader(in).accept(cn, 0);
            var syncMethod = cn.methods.stream().filter(m -> "syncGravityConfig".equals(m.name)).findFirst().orElseThrow();
            Set<String> writtenGravityFields = new HashSet<>();
            for (var insn = syncMethod.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                if (insn instanceof org.objectweb.asm.tree.FieldInsnNode fi
                        && fi.getOpcode() == org.objectweb.asm.Opcodes.PUTFIELD
                        && "net/arna/jcraft/common/gravity/config/GravityChangerConfig".equals(fi.owner)) {
                    writtenGravityFields.add(fi.name);
                }
            }
            for (String gf : List.of("keepWorldLook", "rotationTime", "worldVelocity",
                    "resetGravityOnDimensionChange", "resetGravityOnRespawn", "voidDamageAboveWorld")) {
                assertTrue(writtenGravityFields.contains(gf),
                        "JServerConfig.syncGravityConfig() must synchronize GravityChangerConfig." + gf);
            }
        }
    }

    @Test
    void verifyUiHudAndUxPolish() throws Exception {
        ClassLoader cl = Thread.currentThread().getContextClassLoader();

        // 1. JClientConfig.hudScale default & JCraftAbilityHud clamping + active/variant/universal checks
        var clientCfg = net.arna.jcraft.client.JClientConfig.getInstance();
        float prevScale = clientCfg.getHudScale();
        try {
            assertEquals(1.0, prevScale, 1.0E-5, "Default HUD scale must be 1.0f");
            clientCfg.setHudScale(0.2f);
            assertEquals(0.75, clientCfg.getClampedHudScale(), 1.0E-5, "HUD scale lower clamp must be 0.75f");
            clientCfg.setHudScale(3.0f);
            assertEquals(1.50, clientCfg.getClampedHudScale(), 1.0E-5, "HUD scale upper clamp must be 1.50f");
        } finally {
            clientCfg.setHudScale(prevScale);
        }

        // 2. JoJoRadialWheelScreen smooth cubic ease-out pop-in curve
        assertEquals(0.72, net.arna.jcraft.client.gui.screen.JoJoRadialWheelScreen.computeOpenScale(0L), 1.0E-5,
                "Radial wheel open scale at 0ms must be 0.72");
        float midScale = net.arna.jcraft.client.gui.screen.JoJoRadialWheelScreen.computeOpenScale(
                net.arna.jcraft.client.gui.screen.JoJoRadialWheelScreen.OPEN_ANIM_DURATION_MS / 2);
        assertTrue(midScale > 0.90f && midScale < 1.0f, "Radial wheel open scale at 50% must ease out smoothly (got=" + midScale + ")");
        assertEquals(1.0, net.arna.jcraft.client.gui.screen.JoJoRadialWheelScreen.computeOpenScale(
                net.arna.jcraft.client.gui.screen.JoJoRadialWheelScreen.OPEN_ANIM_DURATION_MS), 1.0E-5,
                "Radial wheel open scale at completion must be 1.0");

        // 3. JCraftConfigScreen exposes all 10 new server options + clientTooltip + font.split tooltip wrapping
        try (InputStream in = cl.getResourceAsStream("net/arna/jcraft/client/gui/screen/JCraftConfigScreen.class")) {
            assertTrue(in != null, "JCraftConfigScreen.class must exist");
            ClassNode cn = new ClassNode();
            new ClassReader(in).accept(cn, 0);
            Set<String> referencedServerFields = new HashSet<>();
            boolean hasClientTooltip = false;
            boolean usesFontSplit = false;
            for (var m : cn.methods) {
                if ("clientTooltip".equals(m.name)) hasClientTooltip = true;
                for (var insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                    if (insn instanceof org.objectweb.asm.tree.FieldInsnNode fi
                            && "net/arna/jcraft/common/config/JServerConfig".equals(fi.owner)) {
                        referencedServerFields.add(fi.name);
                    } else if (insn instanceof org.objectweb.asm.tree.MethodInsnNode mi
                            && "split".equals(mi.name) && "net/minecraft/client/gui/Font".equals(mi.owner)) {
                        usesFontSplit = true;
                    }
                }
            }
            assertTrue(hasClientTooltip, "JCraftConfigScreen must resolve client option tooltips");
            assertTrue(usesFontSplit, "JCraftConfigScreen tooltips must use Font.split for exact word wrapping");
            for (String optField : List.of("CMOON_UTIL_DURATION", "CMOON_ULT_RANGE", "UNIVERSAL_ABILITIES",
                    "SPTW_IGNITE_CAMPFIRES", "SHA_SEARCH_RADIUS", "MIH_ACCELERATE_TICKS", "USE_FOOLISH_SAND",
                    "ENABLE_HITSTOP", "RESET_GRAVITY_ON_RESPAWN", "VOID_DAMAGE_ABOVE_WORLD")) {
                assertTrue(referencedServerFields.contains(optField),
                        "JCraftConfigScreen must expose JServerConfig." + optField);
            }
        }

        // 4. StandGuideScreen encyclopedia cycling, JCraftAbilityHud active-state/scale, JoJoAnimeHudRenderer pills, MainMenuScreen wrap
        try (InputStream in = cl.getResourceAsStream("net/arna/jcraft/client/gui/screen/StandGuideScreen.class")) {
            assertTrue(in != null, "StandGuideScreen.class must exist");
            ClassNode cn = new ClassNode();
            new ClassReader(in).accept(cn, 0);
            assertTrue(cn.methods.stream().anyMatch(m -> "cycleBrowsedStand".equals(m.name)),
                    "StandGuideScreen must expose cycleBrowsedStand encyclopedia navigation");
        }
        try (InputStream in = cl.getResourceAsStream("net/arna/jcraft/client/gui/screen/MainMenuScreen.class")) {
            assertTrue(in != null, "MainMenuScreen.class must exist");
            ClassNode cn = new ClassNode();
            new ClassReader(in).accept(cn, 0);
            assertTrue(cn.methods.stream().anyMatch(m -> "drawWrappedText".equals(m.name)),
                    "MainMenuScreen must wrap Stand info via drawWrappedText");
        }
        try (InputStream in = cl.getResourceAsStream("net/arna/jcraft/client/gui/hud/JCraftAbilityHud.class")) {
            assertTrue(in != null, "JCraftAbilityHud.class must exist");
            ClassNode cn = new ClassNode();
            new ClassReader(in).accept(cn, 0);
            assertTrue(cn.methods.stream().anyMatch(m -> "matchesActiveState".equals(m.name)),
                    "JCraftAbilityHud must highlight actively executing abilities via matchesActiveState");
            assertTrue(cn.methods.stream().anyMatch(m -> "getClampedHudScale".equals(m.name)),
                    "JCraftAbilityHud must expose getClampedHudScale");
        }

        // 5. All new EN & PT-BR UI/HUD translation keys present
        JsonObject enJson = parseJsonObject(RESOURCES_ROOT.resolve("assets/jcraft/lang/en_us.json"));
        JsonObject ptJson = parseJsonObject(RESOURCES_ROOT.resolve("assets/jcraft/lang/pt_br.json"));
        for (String key : List.of(
                "jcraft.config.hud_scale", "jcraft.config.hud_scale.tooltip",
                "jcraft.radial.no_stand", "jcraft.radial.skin_unavailable", "jcraft.radial.skin_named", "jcraft.radial.active_tag",
                "jcraft.guide.my_stand", "jcraft.guide.badge.evolution", "jcraft.guide.badge.preview",
                "jcraft.guide.stand.skins_count", "jcraft.guide.browser_hint",
                "jcraft.hud.time_erase", "jcraft.hud.time_accel")) {
            assertTrue(enJson.has(key) && ptJson.has(key), "EN/PT-BR translations must define " + key);
        }
    }

    @Test
    void verifyEngineeringBuildAndArchitecture() throws Exception {
        ClassLoader cl = Thread.currentThread().getContextClassLoader();

        // 1. Dead @Deprecated(forRemoval=true) RevolverFire class must be removed
        assertTrue(cl.getResource("net/arna/jcraft/common/tickable/RevolverFire.class") == null,
                "Dead RevolverFire.class must be removed");

        // 2. JMenuRegistry & MenuCallPacket must use vanilla MC 26.3 MenuType / ServerPlayer.openMenu (no deprecated MenuRegistry.ofExtended/openExtendedMenu)
        for (String cls : List.of(
                "net/arna/jcraft/api/registry/JMenuRegistry.class",
                "net/arna/jcraft/common/network/c2s/MenuCallPacket.class")) {
            try (InputStream in = cl.getResourceAsStream(cls)) {
                assertTrue(in != null, cls + " must exist");
                ClassNode cn = new ClassNode();
                new ClassReader(in).accept(cn, 0);
                boolean usesDeprecatedMenuRegistry = cn.methods.stream().anyMatch(m -> {
                    for (var insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                        if (insn instanceof org.objectweb.asm.tree.MethodInsnNode mi
                                && "dev/architectury/registry/menu/MenuRegistry".equals(mi.owner)) {
                            return true;
                        }
                    }
                    return false;
                });
                assertTrue(!usesDeprecatedMenuRegistry, cls + " must not call deprecated Architectury MenuRegistry");
            }
        }

        // 3. Clean UTF-8 fabric.mod.json metadata (8 Evolutions, no mojibake)
        String modJsonRaw = Files.readString(RESOURCES_ROOT.resolve("fabric.mod.json"), StandardCharsets.UTF_8);
        assertTrue(!modJsonRaw.contains("Ã") && !modJsonRaw.contains("â€”"),
                "fabric.mod.json must use clean UTF-8 without mojibake");
        assertTrue(modJsonRaw.contains("8 Evoluções"), "fabric.mod.json description must reflect 8 Evolutions");

        // 4. Reproducible JAR build configuration, strict compiler lints, CI workflow, and Architecture docs present
        String buildGradle = Files.readString(Path.of("build.gradle"), StandardCharsets.UTF_8);
        assertTrue(buildGradle.contains("reproducibleFileOrder = true") && buildGradle.contains("preserveFileTimestamps = false"),
                "build.gradle must enforce reproducible JAR archives");
        assertTrue(buildGradle.contains("-Xlint:removal") && buildGradle.contains("-Xlint:deprecation") && buildGradle.contains("-Xlint:unchecked"),
                "build.gradle must enable -Xlint:removal, -Xlint:deprecation, and -Xlint:unchecked compiler checks");
        assertTrue(buildGradle.contains("com.google.j2objc:j2objc-annotations"),
                "build.gradle must provide compileOnly j2objc-annotations for zero-warning Guava compilation");
        assertTrue(buildGradle.contains("tasks.register('deployMod')"), "build.gradle must define deployMod distribution task");

        // 5. JByteBufUtils wire-compatible & bounds-safe enum serialization
        net.minecraft.network.FriendlyByteBuf testBuf = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        net.arna.jcraft.api.misc.JByteBufUtils.writeEnum(testBuf, net.minecraft.core.Direction.NORTH);
        assertTrue(net.arna.jcraft.api.misc.JByteBufUtils.readEnum(testBuf, net.minecraft.core.Direction.class) == net.minecraft.core.Direction.NORTH,
                "JByteBufUtils must round-trip enum values");
        testBuf.writeVarInt(999);
        assertTrue(net.arna.jcraft.api.misc.JByteBufUtils.readEnum(testBuf, net.minecraft.core.Direction.class) == net.minecraft.core.Direction.values()[0],
                "JByteBufUtils must safely clamp out-of-range ordinals");
        testBuf.release();

        // 6. All 16 Fabric CCA component interfaces must extend v8 CardinalComponent (not deprecated v3 Component)
        for (String ccaCls : List.of(
                "net/arna/jcraft/fabric/common/component/entity/GrabComponent.class",
                "net/arna/jcraft/fabric/common/component/entity/GravityComponent.class",
                "net/arna/jcraft/fabric/common/component/entity/TimeStopComponent.class",
                "net/arna/jcraft/fabric/common/component/living/BombTrackerComponent.class",
                "net/arna/jcraft/fabric/common/component/living/CooldownsComponent.class",
                "net/arna/jcraft/fabric/common/component/living/GravityShiftComponent.class",
                "net/arna/jcraft/fabric/common/component/living/GunslingerComponent.class",
                "net/arna/jcraft/fabric/common/component/living/HamonComponent.class",
                "net/arna/jcraft/fabric/common/component/living/HitPropertyComponent.class",
                "net/arna/jcraft/fabric/common/component/living/MiscComponent.class",
                "net/arna/jcraft/fabric/common/component/living/StandComponent.class",
                "net/arna/jcraft/fabric/common/component/living/VampireComponent.class",
                "net/arna/jcraft/fabric/common/component/player/PhComponent.class",
                "net/arna/jcraft/fabric/common/component/player/SpecComponent.class",
                "net/arna/jcraft/fabric/common/component/world/ShockwaveHandlerComponent.class",
                "net/arna/jcraft/fabric/common/component/world/TexasHoldEmComponent.class")) {
            try (InputStream in = cl.getResourceAsStream(ccaCls)) {
                assertTrue(in != null, ccaCls + " must exist");
                ClassNode cn = new ClassNode();
                new ClassReader(in).accept(cn, ClassReader.SKIP_CODE);
                assertTrue(!cn.interfaces.contains("org/ladysnake/cca/api/v3/component/Component"),
                        ccaCls + " must not extend deprecated CCA v3 Component");
                assertTrue(cn.interfaces.contains("org/ladysnake/cca/api/v8/component/CardinalComponent"),
                        ccaCls + " must extend CCA v8 CardinalComponent");
            }
        }

        Path ciYml = Path.of(".github/workflows/ci.yml");
        assertTrue(Files.isRegularFile(ciYml), "GitHub Actions CI workflow .github/workflows/ci.yml must exist");
        String ciText = Files.readString(ciYml, StandardCharsets.UTF_8);
        assertTrue(ciText.contains("gradlew") && ciText.contains("build"), "CI workflow must invoke gradlew build");

        Path archMd = Path.of("ARCHITECTURE.md");
        assertTrue(Files.isRegularFile(archMd), "ARCHITECTURE.md must exist");
        String archText = Files.readString(archMd, StandardCharsets.UTF_8);
        assertTrue(archText.contains("verifyDedicatedServerIsolation") && archText.contains("GravityChangerConfig"),
                "ARCHITECTURE.md must document Dedicated-Server Isolation and Config Unification");
    }

    @Test
    void verifyOriginStandAndArsenal() throws Exception {
        ClassLoader cl = JCraft263ValidationTest.class.getClassLoader();

        // 1. Stand JSON, Pose JSON, Geo & Animations
        JsonObject standObj = parseJsonObject(RESOURCES_ROOT.resolve("data/jcraft/stands/origin.json"));
        assertTrue(standObj.get("evolution").getAsBoolean(), "Origin stand must require evolution");
        JsonObject originEvo = parseJsonObject(RESOURCES_ROOT.resolve("data/jcraft/evolutions/the_world_over_heaven_to_origin.json"));
        assertEquals("jcraft:requiem_arrow", originEvo.get("item").getAsString(), "Origin evolution item must be requiem_arrow");
        assertEquals("jcraft:the_world_over_heaven", originEvo.get("stand").getAsString(), "Origin evolution base stand must be TWOH");
        assertEquals("jcraft:origin", originEvo.get("target").getAsString(), "Origin evolution target must be Origin");
        JsonObject mobBlacklist = parseJsonObject(RESOURCES_ROOT.resolve("data/jcraft/tags/jcraft/stand_type/mob_stand_blacklist.json"));
        boolean originBlacklisted = false;
        for (JsonElement el : mobBlacklist.getAsJsonArray("values")) {
            if ("jcraft:origin".equals(el.getAsString())) originBlacklisted = true;
        }
        assertTrue(originBlacklisted, "mob_stand_blacklist.json must contain jcraft:origin");
        assertEquals("jcraft:origin_summon",
                standObj.getAsJsonObject("summon_data").getAsJsonObject("sound").get("sound_id").getAsString(),
                "Origin summon sound must match JSoundRegistry");

        String poseRaw = Files.readString(RESOURCES_ROOT.resolve("assets/jcraft/poses/origin/humanoid.json"), StandardCharsets.UTF_8);
        JsonObject poseObj = parseJsonObject(RESOURCES_ROOT.resolve("assets/jcraft/poses/origin/humanoid.json"));
        assertEquals("group", poseObj.get("type").getAsString(), "Origin pose type must be group");
        assertTrue(!poseRaw.contains("\"body\"") && !poseRaw.contains("\"head\""),
                "Origin player pose must not twist player torso/body or head");

        String geoRaw = Files.readString(RESOURCES_ROOT.resolve("assets/jcraft/geo/origin.geo.json"), StandardCharsets.UTF_8);
        JsonObject geoObj = parseJsonObject(RESOURCES_ROOT.resolve("assets/jcraft/geo/origin.geo.json"));
        JsonArray geoBones = geoObj.getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones");
        JsonArray basePivot = geoBones.get(0).getAsJsonObject().getAsJsonArray("pivot");
        assertEquals(19.25, basePivot.get(1).getAsDouble(), 0.001, "origin.geo.json base pivot Y must match 19.25");
        for (String bone : List.of("base", "Stand", "torso", "body", "upperBody", "head",
                "chest_core", "back_core", "cloak_back", "cloak_back_lower",
                "crown_halo", "void_ring_outer", "void_ring_inner", "wing_left_upper", "wing_right_upper")) {
            assertTrue(geoRaw.contains("\"" + bone + "\""), "origin.geo.json must contain bone: " + bone);
        }

        String animRaw = Files.readString(RESOURCES_ROOT.resolve("assets/jcraft/animations/origin.animation.json"), StandardCharsets.UTF_8);
        assertTrue(animRaw.contains("\"vector\":"), "origin.animation.json must use AzureLib 1.8.0 vector objects");
        assertTrue(animRaw.contains("\"easing\":"), "origin.animation.json must use AzureLib easing curves");
        JsonObject animObj = parseJsonObject(RESOURCES_ROOT.resolve("assets/jcraft/animations/origin.animation.json"));
        JsonObject anims = animObj.getAsJsonObject("animations");
        List<String> expectedOriginClips = List.of(
                "idle", "summon", "block", "light", "light_followup", "heavy", "barrage",
                "special1", "special2", "special3", "uppercut", "counter", "counter_miss",
                "grab", "grab_hit", "ultimate", "utility", "time_stop", "overwrite",
                "itemthrow_charge", "itemthrow");
        List<String> secondaryBones = List.of(
                "wing_left_mid", "wing_left_lower", "wing_right_mid", "wing_right_lower",
                "cloak_back_lower", "cloak_left", "cloak_right",
                "pauldron_left", "pauldron_right", "crown_halo", "chest_core");
        for (String anim : expectedOriginClips) {
            assertTrue(anims.has(anim), "origin.animation.json must define animation: " + anim);
            JsonObject bones = anims.getAsJsonObject(anim).getAsJsonObject("bones");
            assertTrue(bones != null && bones.has("base"), "origin.animation.json '" + anim + "' must reset base bone rotation");
            for (String sec : secondaryBones) {
                assertTrue(bones.has(sec), "origin.animation.json '" + anim + "' must animate secondary bone: " + sec);
            }
        }
        for (String showcaseClip : List.of("summon", "idle", "heavy", "time_stop")) {
            JsonObject cBones = anims.getAsJsonObject(showcaseClip).getAsJsonObject("bones");
            int clipKfs = 0;
            for (var bEntry : cBones.entrySet()) {
                JsonObject bObj = bEntry.getValue().getAsJsonObject();
                for (String ch : List.of("rotation", "position", "scale")) {
                    if (bObj.has(ch) && bObj.get(ch).isJsonObject()) {
                        JsonObject chObj = bObj.getAsJsonObject(ch);
                        clipKfs += chObj.has("vector") ? 1 : chObj.size();
                    }
                }
            }
            assertTrue(clipKfs >= 90, "origin.animation.json '" + showcaseClip + "' must have >= 90 keyframes (actual=" + clipKfs + ")");
        }
        JsonObject originTossJson = parseJsonObject(
                RESOURCES_ROOT.resolve("data/jcraft/movesets/stand/origin/default/toss/item_toss.json"));
        assertTrue("ITEM_TOSS_CHARGE".equals(originTossJson.get("anim_state").getAsString())
                        && "ITEM_TOSS".equals(originTossJson.getAsJsonObject("followup").get("anim_state").getAsString()),
                "Origin item_toss.json must bind ITEM_TOSS_CHARGE and followup ITEM_TOSS");
        JsonObject originBarrageAnim = anims.getAsJsonObject("barrage");
        JsonObject originBarrageBones = originBarrageAnim.getAsJsonObject("bones");
        for (String reqBone : List.of("upperBody", "armRight", "lower_armRight", "armLeft", "lower_armLeft",
                "pauldron_left", "pauldron_right", "wing_left_upper", "wing_left_mid", "wing_left_lower",
                "wing_right_upper", "wing_right_mid", "wing_right_lower", "void_ring_outer", "void_ring_inner",
                "cloak_back", "cloak_back_lower", "cloak_left", "cloak_right",
                "barrage_right_arm", "barrage_right_arm2", "barrage_right_arm3",
                "barrage_left_arm", "barrage_left_arm2", "barrage_left_arm3")) {
            assertTrue(originBarrageBones.has(reqBone), "origin.animation.json barrage must animate bone: " + reqBone);
        }
        int originBarrageKfs = 0;
        for (var boneEntry : originBarrageBones.entrySet()) {
            JsonObject bObj = boneEntry.getValue().getAsJsonObject();
            for (String ch : List.of("rotation", "position", "scale")) {
                if (bObj.has(ch) && bObj.get(ch).isJsonObject()) {
                    JsonObject chObj = bObj.getAsJsonObject(ch);
                    originBarrageKfs += chObj.has("vector") ? 1 : chObj.size();
                }
            }
        }
        assertTrue(originBarrageKfs >= 300, "origin.animation.json barrage must have >= 300 keyframes (actual=" + originBarrageKfs + ")");
        for (String smearArm : List.of("barrage_right_arm", "barrage_left_arm")) {
            JsonObject scaleObj = originBarrageBones.getAsJsonObject(smearArm).getAsJsonObject("scale");
            boolean hasStretch = false;
            for (var kf : scaleObj.entrySet()) {
                JsonArray vec = kf.getValue().getAsJsonObject().getAsJsonArray("vector");
                if (vec != null && vec.get(2).getAsDouble() >= 1.8) {
                    hasStretch = true;
                    break;
                }
            }
            assertTrue(hasStretch, "origin.animation.json barrage " + smearArm + " must include smear-frame Z scale >= 1.8");
        }
        for (String ringBone : List.of("void_ring_outer", "void_ring_inner")) {
            JsonObject rotObj = originBarrageBones.getAsJsonObject(ringBone).getAsJsonObject("rotation");
            assertTrue(rotObj != null && rotObj.size() >= 4,
                    "origin.animation.json barrage " + ringBone + " must animate accelerated counter-spin (>= 4 keyframes)");
        }

        JsonObject originBarrageMoveJson = parseJsonObject(
                RESOURCES_ROOT.resolve("data/jcraft/movesets/stand/origin/default/barrage/eclipse_barrage.json"));
        JsonObject bm = originBarrageMoveJson.getAsJsonObject("move");
        assertTrue("jcraft:shared_main_barrage_attack".equals(bm.get("type").getAsString()),
                "Origin native barrage must use MainBarrageAttack");
        assertTrue(bm.get("stun").getAsInt() >= 30 && bm.get("windup").getAsInt() == 0,
                "Origin native barrage must have 30-tick combo stun and 0 windup");
        assertTrue(bm.getAsJsonObject("attack_extras").get("shockwaves").getAsBoolean()
                && bm.getAsJsonObject("extras").get("is_holdable").getAsBoolean(),
                "Origin native barrage must enable shockwaves and holdable release-cancel");
        assertTrue(bm.get("move_distance").getAsDouble() <= 0.9,
                "Origin native barrage move_distance must stay <= 0.9 so dynamic first-person translucency engages like Star Platinum");

        // 2. Textures (5 stand textures + 8 ability icons + 4 stand discs)
        Path texRoot = RESOURCES_ROOT.resolve("assets/jcraft/textures/entity/stands/origin");
        for (String tex : List.of("default.png", "skin1.png", "skin2.png", "skin3.png", "skin4.png", "skin5.png", "glow.png")) {
            var img = javax.imageio.ImageIO.read(texRoot.resolve(tex).toFile());
            assertTrue(img != null && img.getWidth() == 512 && img.getHeight() == 512,
                    "Origin texture must be 512x512: " + tex);
        }
        Path iconRoot = RESOURCES_ROOT.resolve("assets/jcraft/textures/gui/ability_icons/origin");
        for (String icon : List.of("light.png", "heavy.png", "barrage.png", "special1.png", "special2.png", "special3.png", "ult.png", "utility.png")) {
            var img = javax.imageio.ImageIO.read(iconRoot.resolve(icon).toFile());
            assertTrue(img != null && img.getWidth() == 32 && img.getHeight() == 32,
                    "Origin ability icon must be 32x32: " + icon);
        }
        for (int s = 0; s < 6; s++) {
            var discImg = javax.imageio.ImageIO.read(RESOURCES_ROOT.resolve("assets/jcraft/textures/item/stand_disc_origin_" + s + ".png").toFile());
            assertTrue(discImg != null && discImg.getWidth() == 16 && discImg.getHeight() == 16,
                    "Origin stand disc texture must be 16x16 for skin " + s);
            parseJsonObject(RESOURCES_ROOT.resolve("assets/jcraft/items/stand_disc_origin_" + s + ".json"));
            parseJsonObject(RESOURCES_ROOT.resolve("assets/jcraft/models/item/stand_disc_origin_" + s + ".json"));
        }

        // 3. Synthesized OGG Sounds (12 dedicated Origin clips) + sounds.json + subtitles + 9 Movesets + Translations
        JsonObject soundsObj = parseJsonObject(RESOURCES_ROOT.resolve("assets/jcraft/sounds.json"));
        JsonObject enUsSnd = parseJsonObject(RESOURCES_ROOT.resolve("assets/jcraft/lang/en_us.json"));
        JsonObject ptBrSnd = parseJsonObject(RESOURCES_ROOT.resolve("assets/jcraft/lang/pt_br.json"));
        List<String> originSounds = List.of(
                "origin_summon", "origin_desummon", "origin_barrage", "origin_heavy",
                "origin_ult", "origin_bind", "origin_light", "origin_special1",
                "origin_special2", "origin_grab", "origin_grab_hit", "origin_counter");
        for (String snd : originSounds) {
            assertTrue(soundsObj.has(snd), "sounds.json must define " + snd);
            Path ogg = RESOURCES_ROOT.resolve("assets/jcraft/sounds/origin/" + snd + ".ogg");
            assertTrue(Files.isRegularFile(ogg) && Files.size(ogg) > 4096L, "OGG sound must exist and exceed 4KB: " + snd);
            byte[] header = Files.readAllBytes(ogg);
            assertTrue(header.length >= 4 && header[0] == 'O' && header[1] == 'g' && header[2] == 'g' && header[3] == 'S',
                    "OGG sound must start with valid OggS header: " + snd);
            String subKey = "subtitles.jcraft." + snd;
            assertTrue(enUsSnd.has(subKey), "en_us.json must define subtitle key: " + subKey);
            assertTrue(ptBrSnd.has(subKey), "pt_br.json must define subtitle key: " + subKey);
        }
        List<Path> originMovesets = collectJsonFiles(RESOURCES_ROOT.resolve("data/jcraft/movesets/stand/origin/default"));
        assertEquals(9, originMovesets.size(), "All 9 default Origin moveset JSONs must exist");
        for (Path ms : originMovesets) {
            parseJsonObject(ms);
        }
        assertTrue(Files.readString(RESOURCES_ROOT.resolve("data/jcraft/movesets/stand/origin/default/light/abyssal_lash.json"), StandardCharsets.UTF_8)
                .contains("\"jcraft:origin_light\""), "abyssal_lash.json must trigger jcraft:origin_light");
        assertTrue(Files.readString(RESOURCES_ROOT.resolve("data/jcraft/movesets/stand/origin/default/special1/soul_sever.json"), StandardCharsets.UTF_8)
                .contains("\"jcraft:origin_special1\""), "soul_sever.json must trigger jcraft:origin_special1");
        assertTrue(Files.readString(RESOURCES_ROOT.resolve("data/jcraft/movesets/stand/origin/default/special2/void_flurry.json"), StandardCharsets.UTF_8)
                .contains("\"jcraft:origin_special2\""), "void_flurry.json must trigger jcraft:origin_special2");
        String graspRaw = Files.readString(RESOURCES_ROOT.resolve("data/jcraft/movesets/stand/origin/default/special3/void_grasp.json"), StandardCharsets.UTF_8);
        assertTrue(graspRaw.contains("\"jcraft:origin_grab\"") && graspRaw.contains("\"jcraft:origin_grab_hit\""),
                "void_grasp.json must trigger jcraft:origin_grab and jcraft:origin_grab_hit");

        JsonObject originLightJson = parseJsonObject(
                RESOURCES_ROOT.resolve("data/jcraft/movesets/stand/origin/default/light/abyssal_lash.json"));
        JsonObject originFollowup = originLightJson.getAsJsonObject("followup");
        assertTrue(originFollowup != null && "LIGHT_FOLLOWUP".equals(originFollowup.get("anim_state").getAsString()),
                "abyssal_lash.json must define LIGHT_FOLLOWUP followup");
        assertTrue("CRUSH".equals(originFollowup.getAsJsonObject("move").getAsJsonObject("attack_extras").get("hit_animation").getAsString())
                        && originFollowup.getAsJsonObject("move").getAsJsonObject("attack_extras").has("extra_hit_boxes"),
                "Origin LIGHT_FOLLOWUP must use CRUSH hit_animation and extra_hit_boxes");
        assertTrue("HIGH".equals(originLightJson.getAsJsonObject("crouching_variant").getAsJsonObject("move")
                        .getAsJsonObject("attack_extras").get("hit_animation").getAsString())
                        && "LOW".equals(originLightJson.getAsJsonObject("move")
                        .getAsJsonObject("attack_extras").get("hit_animation").getAsString()),
                "Origin abyssal_lash must assign LOW/HIGH HitAnimations");

        JsonObject originHeavyJson = parseJsonObject(
                RESOURCES_ROOT.resolve("data/jcraft/movesets/stand/origin/default/heavy/obsidian_judgement.json"));
        JsonObject originSlamCr = originHeavyJson.getAsJsonObject("crouching_variant");
        assertTrue(originSlamCr != null && "GRAB_HIT".equals(originSlamCr.get("anim_state").getAsString())
                        && "CRUSH".equals(originSlamCr.getAsJsonObject("move").getAsJsonObject("attack_extras").get("hit_animation").getAsString())
                        && originSlamCr.getAsJsonObject("move").getAsJsonObject("attack_extras").has("extra_hit_boxes"),
                "obsidian_judgement.json must define crouching Gravity Slam variant with GRAB_HIT, CRUSH and extra_hit_boxes");

        for (String extraKey : List.of(
                "move.jcraft.origin.default.light_followup.name",
                "move.jcraft.origin.default.light_followup.description",
                "move.jcraft.origin.default.gravity_slam.name",
                "move.jcraft.origin.default.gravity_slam.description")) {
            assertTrue(enUsSnd.has(extraKey) && ptBrSnd.has(extraKey), "Both lang files must define " + extraKey);
        }

        assertEquals(0x00FFAA,
                net.arna.jcraft.client.rendering.JoJoOnomatopoeiaRenderer.resolveOriginGlyphColor(0, 0x00FFAA, false, false),
                "Custom Chroma RGB must override Origin onomatopoeia color");
        assertEquals(0xF5243D,
                net.arna.jcraft.client.rendering.JoJoOnomatopoeiaRenderer.resolveOriginGlyphColor(1, -1, false, false),
                "Origin Skin 1 must tint onomatopoeia Crimson Eclipse");
        assertEquals(0x24DBFF,
                net.arna.jcraft.client.rendering.JoJoOnomatopoeiaRenderer.resolveOriginGlyphColor(2, -1, false, false),
                "Origin Skin 2 must tint onomatopoeia Astral Cyan");
        assertEquals(0xDCE6FF,
                net.arna.jcraft.client.rendering.JoJoOnomatopoeiaRenderer.resolveOriginGlyphColor(4, -1, false, true),
                "Origin Skin 4 must tint onomatopoeia silver-abyssal");
        assertEquals(0xFFFDF2,
                net.arna.jcraft.client.rendering.JoJoOnomatopoeiaRenderer.resolveOriginGlyphColor(5, -1, false, true),
                "Origin Skin 5 barrage must tint onomatopoeia radiant celestial");

        try (InputStream sndIn = cl.getResourceAsStream("net/arna/jcraft/api/registry/JSoundRegistry.class")) {
            assertTrue(sndIn != null, "JSoundRegistry.class must exist");
            ClassNode sndCn = new ClassNode();
            new ClassReader(sndIn).accept(sndCn, ClassReader.SKIP_CODE);
            for (String regField : List.of(
                    "ORIGIN_SUMMON", "ORIGIN_DESUMMON", "ORIGIN_BARRAGE", "ORIGIN_HEAVY",
                    "ORIGIN_ULT", "ORIGIN_BIND", "ORIGIN_LIGHT", "ORIGIN_SPECIAL1",
                    "ORIGIN_SPECIAL2", "ORIGIN_GRAB", "ORIGIN_GRAB_HIT", "ORIGIN_COUNTER")) {
                assertTrue(sndCn.fields.stream().anyMatch(f -> regField.equals(f.name)),
                        "JSoundRegistry must declare " + regField);
            }
        }
        try (InputStream oeIn = cl.getResourceAsStream("net/arna/jcraft/common/entity/stand/OriginEntity.class")) {
            assertTrue(oeIn != null, "OriginEntity.class must exist");
            ClassNode oeCn = new ClassNode();
            new ClassReader(oeIn).accept(oeCn, ClassReader.SKIP_CODE);
            assertTrue(oeCn.fields.stream().anyMatch(f -> "LIGHT_FOLLOWUP".equals(f.name))
                            && oeCn.fields.stream().anyMatch(f -> "GRAVITY_SLAM".equals(f.name)),
                    "OriginEntity must declare LIGHT_FOLLOWUP and GRAVITY_SLAM");
            assertTrue(oeCn.methods.stream().anyMatch(m -> "desummon".equals(m.name) && "(Z)V".equals(m.desc))
                            && oeCn.methods.stream().anyMatch(m -> "setState".equals(m.name)),
                    "OriginEntity must override desummon(boolean) and setState(...)");
        }
        try (InputStream orIn = cl.getResourceAsStream("net/arna/jcraft/client/renderer/entity/stands/OriginRenderer.class");
             InputStream omIn = cl.getResourceAsStream("net/arna/jcraft/client/renderer/entity/stands/OriginRenderer$OriginModelRenderer.class");
             InputStream ogIn = cl.getResourceAsStream("net/arna/jcraft/client/renderer/entity/layer/OriginGlowLayer.class")) {
            assertTrue(orIn != null && omIn != null && ogIn != null,
                    "OriginRenderer, OriginModelRenderer and OriginGlowLayer classes must exist");
            ClassNode orCn = new ClassNode();
            new ClassReader(orIn).accept(orCn, ClassReader.SKIP_CODE);
            assertTrue(orCn.methods.stream().anyMatch(m -> "getEffectiveAlpha".equals(m.name)),
                    "OriginRenderer must declare getEffectiveAlpha for combat translucency");
        }

        JsonObject enUs = parseJsonObject(RESOURCES_ROOT.resolve("assets/jcraft/lang/en_us.json"));
        JsonObject ptBr = parseJsonObject(RESOURCES_ROOT.resolve("assets/jcraft/lang/pt_br.json"));
        for (String key : List.of("entity.jcraft.origin", "key.jcraft.origin_arsenal",
                "jcraft.config.origin_free_binds", "jcraft.origin.arsenal.title", "jcraft.origin.preset.supreme_time_lord",
                "jcraft.origin.tab.studio", "jcraft.origin.tab.profiles", "jcraft.origin.chroma.title",
                "jcraft.origin.profile.saved", "jcraft.origin.synergy.chrono_sovereign")) {
            assertTrue(enUs.has(key), "en_us.json must define Origin key: " + key);
            assertTrue(ptBr.has(key), "pt_br.json must define Origin key: " + key);
        }

        // 4. OriginProfile NBT & Wire round-trip + OriginSynergy engine verification
        net.arna.jcraft.common.stand.OriginProfile prof = new net.arna.jcraft.common.stand.OriginProfile(
                "Boss Killer",
                java.util.Map.of(net.arna.jcraft.api.attack.enums.MoveClass.BARRAGE, "jcraft:star_platinum#barrage"),
                4, 0x00FFAA);
        net.arna.jcraft.common.stand.OriginProfile decodedNbt = net.arna.jcraft.common.stand.OriginProfile.fromNbt(prof.toNbt());
        assertTrue(decodedNbt != null && "Boss Killer".equals(decodedNbt.name())
                && decodedNbt.skin() == 4 && decodedNbt.customGlowRgb() == 0x00FFAA
                && "jcraft:star_platinum#barrage".equals(decodedNbt.slots().get(net.arna.jcraft.api.attack.enums.MoveClass.BARRAGE)),
                "OriginProfile NBT round-trip must preserve name, skin, glowRgb and slots");
        net.minecraft.network.FriendlyByteBuf pBuf = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        prof.writeBuf(pBuf);
        net.arna.jcraft.common.stand.OriginProfile decodedBuf = net.arna.jcraft.common.stand.OriginProfile.readBuf(pBuf);
        pBuf.release();
        assertTrue("Boss Killer".equals(decodedBuf.name()) && decodedBuf.customGlowRgb() == 0x00FFAA,
                "OriginProfile FriendlyByteBuf round-trip must preserve build data");

        var chronoSyn = net.arna.jcraft.common.stand.OriginSynergy.evaluateCategories(List.of(
                net.arna.jcraft.common.stand.OriginSkillCatalog.SkillCategory.TIME_SPACE,
                net.arna.jcraft.common.stand.OriginSkillCatalog.SkillCategory.TIME_SPACE,
                net.arna.jcraft.common.stand.OriginSkillCatalog.SkillCategory.TIME_SPACE));
        assertTrue(chronoSyn.isActive(net.arna.jcraft.common.stand.OriginSynergy.SynergyType.CHRONO_SOVEREIGN),
                "3x TIME_SPACE skills must activate CHRONO_SOVEREIGN synergy");
        assertTrue(!chronoSyn.isActive(net.arna.jcraft.common.stand.OriginSynergy.SynergyType.OMNIPOTENT_HARMONY),
                "Single-category build must not activate OMNIPOTENT_HARMONY");

        var harmonySyn = net.arna.jcraft.common.stand.OriginSynergy.evaluateCategories(List.of(
                net.arna.jcraft.common.stand.OriginSkillCatalog.SkillCategory.HEAVY,
                net.arna.jcraft.common.stand.OriginSkillCatalog.SkillCategory.HEAVY,
                net.arna.jcraft.common.stand.OriginSkillCatalog.SkillCategory.HEAVY,
                net.arna.jcraft.common.stand.OriginSkillCatalog.SkillCategory.RANGED,
                net.arna.jcraft.common.stand.OriginSkillCatalog.SkillCategory.RANGED,
                net.arna.jcraft.common.stand.OriginSkillCatalog.SkillCategory.MOBILITY,
                net.arna.jcraft.common.stand.OriginSkillCatalog.SkillCategory.BARRAGE));
        assertTrue(harmonySyn.isActive(net.arna.jcraft.common.stand.OriginSynergy.SynergyType.OBSIDIAN_JUGGERNAUT)
                && harmonySyn.isActive(net.arna.jcraft.common.stand.OriginSynergy.SynergyType.ASTRAL_ARTILLERY)
                && harmonySyn.isActive(net.arna.jcraft.common.stand.OriginSynergy.SynergyType.PHANTOM_TEMPEST)
                && harmonySyn.isActive(net.arna.jcraft.common.stand.OriginSynergy.SynergyType.OMNIPOTENT_HARMONY),
                "Multi-category build must activate Heavy, Ranged, Tempest & Harmony synergies");

        // 5. Build code encode/decode round-trip & malformed rejection
        String buildCode = net.arna.jcraft.common.stand.OriginProfile.encodeBuildCode(prof);
        assertTrue(buildCode.startsWith(net.arna.jcraft.common.stand.OriginProfile.BUILD_CODE_PREFIX),
                "Origin build code must start with ORIGIN1: prefix");
        net.arna.jcraft.common.stand.OriginProfile decodedCode = net.arna.jcraft.common.stand.OriginProfile.decodeBuildCode(buildCode);
        assertTrue(decodedCode != null && decodedCode.skin() == 4 && decodedCode.customGlowRgb() == 0x00FFAA
                && "jcraft:star_platinum#barrage".equals(decodedCode.slots().get(net.arna.jcraft.api.attack.enums.MoveClass.BARRAGE)),
                "Origin build code decode must round-trip skin, glowRgb and slots");
        assertTrue(net.arna.jcraft.common.stand.OriginProfile.decodeBuildCode("INVALID_CODE") == null,
                "Malformed build code must safely return null");

        // 6. Anti-exploit Ultimate cap, duplicate sanitization, shared cooldown & grab/finisher/projectile Synergy scaling
        try (InputStream in = cl.getResourceAsStream("net/arna/jcraft/common/config/JServerConfig.class")) {
            assertTrue(in != null, "JServerConfig.class must exist");
            ClassNode cn = new ClassNode();
            new ClassReader(in).accept(cn, 0);
            assertTrue(cn.fields.stream().anyMatch(f -> "ORIGIN_MAX_ULTIMATES".equals(f.name)),
                    "JServerConfig must expose ORIGIN_MAX_ULTIMATES");
        }
        for (String key : List.of(
                "jcraft.serverconfig.option.origin_max_ultimates",
                "jcraft.serverconfig.option.origin_max_ultimates.tooltip",
                "jcraft.origin.arsenal.locked_combat",
                "jcraft.origin.arsenal.duplicate_skill",
                "jcraft.origin.arsenal.max_ultimates",
                "jcraft.origin.studio.anim.barrage",
                "jcraft.origin.profile.copy_code",
                "jcraft.origin.profile.paste_code",
                "jcraft.origin.arsenal.swap_btn",
                "jcraft.origin.arsenal.editing_slot",
                "jcraft.origin.arsenal.equip_action")) {
            assertTrue(enUs.has(key) && ptBr.has(key), "EN/PT-BR must define new Origin key: " + key);
        }
        java.util.Map<net.arna.jcraft.api.attack.enums.MoveClass, String> testSwapMap = java.util.Map.of(
                net.arna.jcraft.api.attack.enums.MoveClass.LIGHT, "jcraft:star_platinum#light",
                net.arna.jcraft.api.attack.enums.MoveClass.SPECIAL1, "jcraft:the_world#special1"
        );
        assertEquals(net.arna.jcraft.api.attack.enums.MoveClass.LIGHT,
                net.arna.jcraft.common.stand.OriginSkillCatalog.findSlotContaining(
                        testSwapMap, net.arna.jcraft.api.attack.enums.MoveClass.SPECIAL1, "jcraft:star_platinum#light"),
                "findSlotContaining must locate other slot owning candidate skill for auto-swap");

        // Verify OriginSynergy projectile multiplier + grab hitMove & finisher scaling without mutating static templates
        float baseProjMult = net.arna.jcraft.common.stand.OriginSynergy.computeProjectileDamageMultiplier(
                net.arna.jcraft.common.stand.OriginSynergy.SynergySummary.EMPTY);
        assertEquals(1.0, baseProjMult, 1.0E-5, "Empty synergy projectile multiplier must be 1.0");
        assertEquals(1.12 * 1.08, net.arna.jcraft.common.stand.OriginSynergy.computeProjectileDamageMultiplier(harmonySyn),
                1.0E-4, "Astral Artillery + Omnipotent Harmony must stack to 1.12 * 1.08 projectile multiplier");

        class TestSynergyMove extends net.arna.jcraft.api.attack.moves.AbstractMove<TestSynergyMove, net.arna.jcraft.common.entity.stand.OriginEntity> {
            TestSynergyMove(int cd, int windup, int dur) { super(cd, windup, dur, 1.0f); }
            @Override public net.arna.jcraft.api.attack.MoveType<TestSynergyMove> getMoveType() { return null; }
            @Override public java.util.Set<net.minecraft.world.entity.LivingEntity> perform(
                    net.arna.jcraft.common.entity.stand.OriginEntity a, net.minecraft.world.entity.LivingEntity u) { return java.util.Set.of(); }
            @Override protected TestSynergyMove getThis() { return this; }
            @Override public TestSynergyMove copy() {
                return copyExtras(new TestSynergyMove(getCooldown(), getWindup(), getDuration()));
            }
        }
        var finChild = new TestSynergyMove(100, 10, 20);
        var finParent = new TestSynergyMove(100, 10, 20).withFinisher(8, finChild);
        var finCloned = finParent.copy();
        net.arna.jcraft.common.stand.OriginSynergy.applyToMoveCopy(
                finCloned, net.arna.jcraft.common.stand.OriginSkillCatalog.SkillCategory.TIME_SPACE, chronoSyn);
        assertTrue(finCloned.getFinisher() != null && finCloned.getFinisher().right() != finChild,
                "AbstractMove.copy() must deep-copy finisher move");
        assertTrue(finCloned.getFinisher().right().getCooldown() < 100 && finChild.getCooldown() == 100,
                "OriginSynergy must scale finisher move without mutating original template");

        // Verify bytecode wiring for AbstractGrabAttack.hitMove copy, OriginSynergy hitMove/finisher traversal, and Attacks projectile scaling
        try (InputStream in = cl.getResourceAsStream("net/arna/jcraft/common/stand/OriginSynergy.class")) {
            assertTrue(in != null, "OriginSynergy.class must exist");
            String raw = new String(in.readAllBytes(), StandardCharsets.ISO_8859_1);
            assertTrue(raw.contains("getHitMove") && raw.contains("getFinisher") && raw.contains("computeProjectileDamageMultiplier"),
                    "OriginSynergy must handle getHitMove, getFinisher and projectile multiplier");
        }
        try (InputStream in = cl.getResourceAsStream("net/arna/jcraft/api/Attacks.class")) {
            assertTrue(in != null, "Attacks.class must exist");
            String raw = new String(in.readAllBytes(), StandardCharsets.ISO_8859_1);
            assertTrue(raw.contains("getSynergyProjectileDamageMultiplier"),
                    "Attacks.damage must apply OriginEntity.getSynergyProjectileDamageMultiplier");
        }

        // 7. New capability interfaces implemented on OriginEntity
        for (Class<?> iface : List.of(
                net.arna.jcraft.api.stand.IIronCapable.class,
                net.arna.jcraft.api.stand.IPoisonCapsuleCapable.class,
                net.arna.jcraft.api.stand.IIceLanceCapable.class,
                net.arna.jcraft.api.stand.IRevolverCapable.class)) {
            assertTrue(iface.isAssignableFrom(net.arna.jcraft.common.entity.stand.OriginEntity.class),
                    "OriginEntity must implement capability interface " + iface.getSimpleName());
        }

        // 8. Dedicated-Server bytecode isolation for Origin & new capability classes
        for (String clsPath : List.of(
                "net/arna/jcraft/common/stand/OriginSkillCatalog.class",
                "net/arna/jcraft/common/stand/OriginProfile.class",
                "net/arna/jcraft/common/stand/OriginSynergy.class",
                "net/arna/jcraft/common/entity/stand/OriginEntity.class",
                "net/arna/jcraft/common/network/c2s/OriginLoadoutPacket.class",
                "net/arna/jcraft/api/stand/IIronCapable.class",
                "net/arna/jcraft/api/stand/IPoisonCapsuleCapable.class",
                "net/arna/jcraft/api/stand/IIceLanceCapable.class",
                "net/arna/jcraft/api/stand/IRevolverCapable.class")) {
            try (InputStream in = cl.getResourceAsStream(clsPath)) {
                assertTrue(in != null, clsPath + " must exist");
                String rawBytes = new String(in.readAllBytes(), StandardCharsets.ISO_8859_1);
                assertTrue(!rawBytes.contains("net/arna/jcraft/client/") && !rawBytes.contains("net/minecraft/client/"),
                        clsPath + " must not reference client classes");
            }
        }

        // 8b. Guard against legacy GLFW event.button() == 0 checks (MC 26.3 SDL3 uses InputConstants.MOUSE_BUTTON_LEFT == 1)
        for (String screenFile : List.of(
                "src/main/java/net/arna/jcraft/client/gui/screen/OriginArsenalScreen.java",
                "src/main/java/net/arna/jcraft/client/gui/screen/JoJoRadialWheelScreen.java")) {
            String src = Files.readString(Path.of(screenFile), StandardCharsets.UTF_8);
            assertTrue(!src.contains("event.button() == 0") && !src.contains("event.button() == 1"),
                    screenFile + " must use InputConstants.MOUSE_BUTTON_LEFT/RIGHT instead of legacy GLFW 0/1");
            assertTrue(src.contains("InputConstants.MOUSE_BUTTON_LEFT"),
                    screenFile + " must handle InputConstants.MOUSE_BUTTON_LEFT");
        }

        // 9. Crosshair-Aligned Nearest-Block Breaking & Occlusion checks
        try (InputStream in = cl.getResourceAsStream("net/arna/jcraft/api/attack/moves/AbstractSimpleAttack.class")) {
            assertTrue(in != null, "AbstractSimpleAttack.class must exist");
            ClassNode cn = new ClassNode();
            new ClassReader(in).accept(cn, 0);
            for (String mName : List.of("raycastAimedBlock", "getAimOrigin", "getAimDirection", "getBlockBreakReach", "shouldUseSimpleBlockBreakage")) {
                assertTrue(cn.methods.stream().anyMatch(m -> mName.equals(m.name)),
                        "AbstractSimpleAttack must define " + mName);
            }
            var bbMethod = cn.methods.stream().filter(m -> "breakBlocks".equals(m.name)).findFirst().orElseThrow();
            boolean callsDirectional = false;
            boolean callsBetweenClosed = false;
            for (var insn = bbMethod.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                if (insn instanceof org.objectweb.asm.tree.MethodInsnNode mi) {
                    if ("setBreakStateDirectional".equals(mi.name)) callsDirectional = true;
                    if ("betweenClosedStream".equals(mi.name)) callsBetweenClosed = true;
                }
            }
            assertTrue(callsDirectional && !callsBetweenClosed,
                    "AbstractSimpleAttack.breakBlocks must use raycast setBreakStateDirectional instead of blind betweenClosedStream");
        }
        try (InputStream in = cl.getResourceAsStream("net/arna/jcraft/common/attack/moves/shared/MainBarrageAttack.class")) {
            assertTrue(in != null, "MainBarrageAttack.class must exist");
            ClassNode cn = new ClassNode();
            new ClassReader(in).accept(cn, 0);
            assertTrue(cn.methods.stream().anyMatch(m -> "shouldUseSimpleBlockBreakage".equals(m.name)),
                    "MainBarrageAttack must override shouldUseSimpleBlockBreakage");
            var perfMethod = cn.methods.stream().filter(m -> "perform".equals(m.name)).findFirst().orElseThrow();
            boolean callsRaycast = false;
            boolean callsBelow = false;
            for (var insn = perfMethod.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                if (insn instanceof org.objectweb.asm.tree.MethodInsnNode mi) {
                    if ("raycastAimedBlock".equals(mi.name)) callsRaycast = true;
                    if ("below".equals(mi.name)) callsBelow = true;
                }
            }
            assertTrue(callsRaycast && !callsBelow,
                    "MainBarrageAttack.perform must use raycastAimedBlock and must not blind-break centerPos.below()");
        }
        try (InputStream in = cl.getResourceAsStream("net/arna/jcraft/common/attack/moves/starplatinum/BlockBreakingAttack.class")) {
            assertTrue(in != null, "BlockBreakingAttack.class must exist");
            ClassNode cn = new ClassNode();
            new ClassReader(in).accept(cn, 0);
            var hookMethod = cn.methods.stream().filter(m -> "performHook".equals(m.name)).findFirst().orElseThrow();
            boolean callsRaycast = false;
            boolean checksBlockHit = false;
            for (var insn = hookMethod.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                if (insn instanceof org.objectweb.asm.tree.FieldInsnNode fi && "BLOCK".equals(fi.name)) {
                    checksBlockHit = true;
                }
                if (insn instanceof org.objectweb.asm.tree.MethodInsnNode mi && "raycastAimedBlock".equals(mi.name)) {
                    callsRaycast = true;
                }
            }
            assertTrue(callsRaycast && checksBlockHit,
                    "BlockBreakingAttack.performHook must call raycastAimedBlock and guard on HitResult.Type.BLOCK");
        }

        // 10. README.md documents Origin & 30 Stands
        String readme = Files.readString(Path.of("README.md"), StandardCharsets.UTF_8);
        assertTrue(readme.contains("Origin") && readme.contains("30 Stands"),
                "README.md must highlight Origin and 30 playable Stands");
    }

    @Test
    void verifyVisualPolishAndGameFeel() throws Exception {
        ClassLoader cl = JCraft263ValidationTest.class.getClassLoader();

        // 1. Runic Circle texture (256x256 with anti-aliased white strokes & alpha)
        Path runicPath = RESOURCES_ROOT.resolve("assets/jcraft/textures/effect/stand_runic_circle.png");
        var runicImg = javax.imageio.ImageIO.read(runicPath.toFile());
        assertTrue(runicImg != null && runicImg.getWidth() == 256 && runicImg.getHeight() == 256,
                "stand_runic_circle.png must be 256x256");

        // 2. All 5 iconic Stand surgical glow.png maps (128x128, non-empty 0.1%..25% surgical pixels)
        for (String standDir : List.of(
                "star_platinum", "star_platinum_the_world", "the_world_over_heaven",
                "king_crimson", "made_in_heaven")) {
            Path glowPath = RESOURCES_ROOT.resolve("assets/jcraft/textures/entity/stands/" + standDir + "/glow.png");
            assertTrue(Files.isRegularFile(glowPath), "Missing iconic emissive texture: " + standDir + "/glow.png");
            var glowImg = javax.imageio.ImageIO.read(glowPath.toFile());
            assertTrue(glowImg != null && glowImg.getWidth() == 128 && glowImg.getHeight() == 128,
                    standDir + "/glow.png must be 128x128");
            int nonEmpty = 0;
            for (int y = 0; y < glowImg.getHeight(); y++) {
                for (int x = 0; x < glowImg.getWidth(); x++) {
                    if (((glowImg.getRGB(x, y) >>> 24) & 0xFF) > 0) {
                        nonEmpty++;
                    }
                }
            }
            double pct = (nonEmpty * 100.0) / (glowImg.getWidth() * glowImg.getHeight());
            assertTrue(pct > 0.1 && pct < 25.0,
                    standDir + "/glow.png must be surgical (nonEmpty=" + String.format("%.2f%%", pct) + ")");
        }

        // 3. Bytecode wiring checks for IconicStandGlowLayer, TWOHEyesLayer overlay fix, and common isolation
        try (InputStream in = cl.getResourceAsStream("net/arna/jcraft/client/renderer/entity/layer/TWOHEyesLayer.class")) {
            assertTrue(in != null, "TWOHEyesLayer.class must exist");
            ClassNode cn = new ClassNode();
            new ClassReader(in).accept(cn, 0);
            boolean setsOverlay = cn.methods.stream().anyMatch(m -> {
                for (var insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                    if (insn instanceof org.objectweb.asm.tree.MethodInsnNode mi && "setPackedOverlay".equals(mi.name)) {
                        return true;
                    }
                }
                return false;
            });
            assertTrue(setsOverlay, "TWOHEyesLayer must call pc.setPackedOverlay");
        }
        for (String rendererCls : List.of(
                "net/arna/jcraft/client/renderer/entity/stands/StarPlatinumRenderer.class",
                "net/arna/jcraft/client/renderer/entity/stands/SPTWRenderer.class",
                "net/arna/jcraft/client/renderer/entity/stands/TheWorldOverHeavenRenderer.class",
                "net/arna/jcraft/client/renderer/entity/stands/KingCrimsonRenderer.class",
                "net/arna/jcraft/client/renderer/entity/stands/MadeInHeavenRenderer.class")) {
            try (InputStream in = cl.getResourceAsStream(rendererCls)) {
                assertTrue(in != null, rendererCls + " must exist");
                String rawBytes = new String(in.readAllBytes(), StandardCharsets.ISO_8859_1);
                assertTrue(rawBytes.contains("IconicStandGlowLayer"), rendererCls + " must attach IconicStandGlowLayer");
            }
        }
        try (InputStream in = cl.getResourceAsStream("net/arna/jcraft/common/util/JVisualFeedback.class")) {
            assertTrue(in != null, "JVisualFeedback.class must exist");
            String rawBytes = new String(in.readAllBytes(), StandardCharsets.ISO_8859_1);
            assertTrue(!rawBytes.contains("net/arna/jcraft/client/") && !rawBytes.contains("net/minecraft/client/"),
                    "JVisualFeedback must remain dedicated-server safe");
        }

        // 4. Client config clamping & damped shake curve bounds
        var cfg = net.arna.jcraft.client.JClientConfig.getInstance();
        float prevShake = cfg.getScreenShakeStrength();
        try {
            assertTrue(cfg.isAuraAfterimagesEnabled() && cfg.isImpactEffectsEnabled() && cfg.isRunicChargeCirclesEnabled(),
                    "Visual polish client toggles must default to enabled");
            cfg.setScreenShakeStrength(-2.0f);
            assertEquals(0.0, cfg.getClampedScreenShakeStrength(), 1.0E-5, "Screen shake lower clamp must be 0.0f");
            cfg.setScreenShakeStrength(5.0f);
            assertEquals(2.0, cfg.getClampedScreenShakeStrength(), 1.0E-5, "Screen shake upper clamp must be 2.0f");
        } finally {
            cfg.setScreenShakeStrength(prevShake);
        }
        float[] disabledShake = net.arna.jcraft.client.rendering.CombatImpactEffects.computeShakeAnglesDeg(false, 1.0f, 5, 6, 1.0f, 0.0f, 0.5f);
        assertTrue(disabledShake[0] == 0.0f && disabledShake[1] == 0.0f && disabledShake[2] == 0.0f,
                "Disabled impact effects must yield zero camera shake");
        float[] activeShake = net.arna.jcraft.client.rendering.CombatImpactEffects.computeShakeAnglesDeg(true, 1.0f, 5, 6, 1.0f, 0.4f, 0.5f);
        assertTrue(Math.abs(activeShake[0]) <= 1.6f && Math.abs(activeShake[1]) <= 1.6f && Math.abs(activeShake[2]) <= 1.4f
                && (Math.abs(activeShake[0]) > 0.0f || Math.abs(activeShake[1]) > 0.0f),
                "Active impact shake must be bounded and non-zero");

        // 5. AuraAfterimageManager uses frozen EntityRenderState snapshot + GhostSubmitCollector (never extractEntity inside renderAll)
        assertTrue(cl.getResource("net/arna/jcraft/client/rendering/AuraAfterimageManager$GhostSubmitCollector.class") != null,
                "AuraAfterimageManager must define GhostSubmitCollector for translucent aura fade");
        try (InputStream in = cl.getResourceAsStream("net/arna/jcraft/client/rendering/AuraAfterimageManager.class")) {
            assertTrue(in != null, "AuraAfterimageManager.class must exist");
            ClassNode cn = new ClassNode();
            new ClassReader(in).accept(cn, 0);
            var renderAll = cn.methods.stream().filter(m -> "renderAll".equals(m.name)).findFirst().orElseThrow();
            boolean callsExtractInRender = false;
            for (var insn = renderAll.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                if (insn instanceof org.objectweb.asm.tree.MethodInsnNode mi && "extractEntity".equals(mi.name)) {
                    callsExtractInRender = true;
                }
            }
            assertTrue(!callsExtractInRender, "AuraAfterimageManager.renderAll must reuse frozen GhostEcho state instead of extracting live entity per frame");
        }

        // 6. EN/PT-BR config keys present
        JsonObject enUs = parseJsonObject(RESOURCES_ROOT.resolve("assets/jcraft/lang/en_us.json"));
        JsonObject ptBr = parseJsonObject(RESOURCES_ROOT.resolve("assets/jcraft/lang/pt_br.json"));
        for (String key : List.of(
                "jcraft.config.aura_afterimages", "jcraft.config.aura_afterimages.tooltip",
                "jcraft.config.impact_effects", "jcraft.config.impact_effects.tooltip",
                "jcraft.config.screen_shake_strength", "jcraft.config.screen_shake_strength.tooltip",
                "jcraft.config.runic_charge_circles", "jcraft.config.runic_charge_circles.tooltip")) {
            assertTrue(enUs.has(key) && ptBr.has(key), "EN/PT-BR must define visual config key: " + key);
        }
    }

    private static ClassNode readClassNode(ClassLoader cl, String resourcePath) throws IOException {
        try (InputStream in = cl.getResourceAsStream(resourcePath)) {
            assertTrue(in != null, resourcePath + " must exist");
            ClassNode cn = new ClassNode();
            new ClassReader(in).accept(cn, 0);
            return cn;
        }
    }

    private static boolean methodCallsName(ClassNode cn, String methodName, String targetMethodName) {
        return cn.methods.stream()
                .filter(m -> methodName.equals(m.name))
                .anyMatch(m -> {
                    for (var insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                        if (insn instanceof org.objectweb.asm.tree.MethodInsnNode mi && targetMethodName.equals(mi.name)) {
                            return true;
                        }
                    }
                    return false;
                });
    }

    private static boolean anyMethodCallsName(ClassNode cn, String targetMethodName) {
        return cn.methods.stream().anyMatch(m -> {
            for (var insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                if (insn instanceof org.objectweb.asm.tree.MethodInsnNode mi && targetMethodName.equals(mi.name)) {
                    return true;
                }
            }
            return false;
        });
    }

    private static boolean anyMethodReferencesOwnerOrField(ClassNode cn, String methodPrefix, String text) {
        return cn.methods.stream()
                .filter(m -> methodPrefix == null || m.name.startsWith(methodPrefix))
                .anyMatch(m -> {
                    for (var insn = m.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                        if (insn instanceof org.objectweb.asm.tree.MethodInsnNode mi
                                && (mi.owner.contains(text) || mi.name.contains(text) || mi.desc.contains(text))) {
                            return true;
                        }
                        if (insn instanceof org.objectweb.asm.tree.FieldInsnNode fi
                                && (fi.owner.contains(text) || fi.name.contains(text) || fi.desc.contains(text))) {
                            return true;
                        }
                        if (insn instanceof org.objectweb.asm.tree.TypeInsnNode ti && ti.desc.contains(text)) {
                            return true;
                        }
                    }
                    return false;
                });
    }

    @Test
    void verifyP0SecurityExploitsAndCrashes() throws Exception {
        ClassLoader cl = JCraft263ValidationTest.class.getClassLoader();

        // 1. IntOption / FloatOption / EnumOption clamping on FriendlyByteBuf & JSON read
        var intOpt = new net.arna.jcraft.api.serverconfig.IntOption(
                net.minecraft.resources.Identifier.fromNamespaceAndPath("jcraft", "test_p0_int_clamp"),
                net.minecraft.resources.Identifier.fromNamespaceAndPath("jcraft", "test"),
                2, 0, 9
        );
        var lowBuf = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        lowBuf.writeVarInt(-50);
        intOpt.read(lowBuf);
        lowBuf.release();
        assertEquals(0, intOpt.getValue(), "IntOption.read must clamp values below min to min (0)");

        var highBuf = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        highBuf.writeVarInt(999);
        intOpt.read(highBuf);
        highBuf.release();
        assertEquals(9, intOpt.getValue(), "IntOption.read must clamp values above max to max (9)");

        var fOpt = new net.arna.jcraft.api.serverconfig.FloatOption(
                net.minecraft.resources.Identifier.fromNamespaceAndPath("jcraft", "test_p0_float_clamp"),
                net.minecraft.resources.Identifier.fromNamespaceAndPath("jcraft", "test"),
                1.0f, 0.0f, 10.0f
        );
        for (float[] testCase : new float[][]{
                {-5.0f, 0.0f},
                {50.0f, 10.0f},
                {Float.NaN, fOpt.getDefaultValue()},
                {Float.POSITIVE_INFINITY, fOpt.getDefaultValue()}
        }) {
            var fBuf = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
            fBuf.writeFloat(testCase[0]);
            fOpt.read(fBuf);
            fBuf.release();
            assertEquals(testCase[1], fOpt.getValue(), 1.0E-5,
                    "FloatOption.read must sanitize/clamp input " + testCase[0]);
        }

        var enumOpt = new net.arna.jcraft.api.serverconfig.EnumOption<>(
                net.minecraft.resources.Identifier.fromNamespaceAndPath("jcraft", "test_p0_enum_clamp"),
                net.minecraft.resources.Identifier.fromNamespaceAndPath("jcraft", "test"),
                net.minecraft.core.Direction.class,
                net.minecraft.core.Direction.NORTH
        );
        var eLowBuf = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        eLowBuf.writeVarInt(-1);
        enumOpt.read(eLowBuf);
        eLowBuf.release();
        assertEquals(net.minecraft.core.Direction.values()[0], enumOpt.getValue(),
                "EnumOption.read must clamp negative ordinals to index 0");

        var eHighBuf = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        eHighBuf.writeVarInt(999);
        enumOpt.read(eHighBuf);
        eHighBuf.release();
        assertEquals(net.minecraft.core.Direction.values()[net.minecraft.core.Direction.values().length - 1], enumOpt.getValue(),
                "EnumOption.read must clamp out-of-bounds ordinals to last constant");

        // 2. StandRotationPacket finite & step clamping + bytecode collision checks
        assertTrue(net.arna.jcraft.common.network.c2s.StandRotationPacket.isValidTransform(10.0, 64.0, -5.0, 90.0f, -45.0f),
                "StandRotationPacket.isValidTransform accepts finite coords/angles");
        assertTrue(!net.arna.jcraft.common.network.c2s.StandRotationPacket.isValidTransform(Double.NaN, 64.0, 0.0, 0.0f, 0.0f),
                "StandRotationPacket.isValidTransform rejects NaN X");
        assertTrue(!net.arna.jcraft.common.network.c2s.StandRotationPacket.isValidTransform(0.0, Double.POSITIVE_INFINITY, 0.0, 0.0f, 0.0f),
                "StandRotationPacket.isValidTransform rejects Infinity Y");
        assertTrue(!net.arna.jcraft.common.network.c2s.StandRotationPacket.isValidTransform(0.0, 0.0, Double.NEGATIVE_INFINITY, 0.0f, 0.0f),
                "StandRotationPacket.isValidTransform rejects -Infinity Z");
        assertTrue(!net.arna.jcraft.common.network.c2s.StandRotationPacket.isValidTransform(0.0, 0.0, 0.0, Float.NaN, 0.0f),
                "StandRotationPacket.isValidTransform rejects NaN yaw");
        assertTrue(!net.arna.jcraft.common.network.c2s.StandRotationPacket.isValidTransform(0.0, 0.0, 0.0, 0.0f, Float.POSITIVE_INFINITY),
                "StandRotationPacket.isValidTransform rejects Infinity pitch");

        Vec3 smallStep = net.arna.jcraft.common.network.c2s.StandRotationPacket.clampStep(
                new Vec3(0, 0, 0), new Vec3(1.0, 0, 0),
                net.arna.jcraft.common.network.c2s.StandRotationPacket.MAX_STEP_PER_PACKET);
        assertEquals(1.0, smallStep.length(), 1.0E-6, "Small StandRotationPacket step preserved");
        Vec3 largeStep = net.arna.jcraft.common.network.c2s.StandRotationPacket.clampStep(
                new Vec3(0, 0, 0), new Vec3(20.0, 0, 0),
                net.arna.jcraft.common.network.c2s.StandRotationPacket.MAX_STEP_PER_PACKET);
        assertEquals(net.arna.jcraft.common.network.c2s.StandRotationPacket.MAX_STEP_PER_PACKET, largeStep.length(), 1.0E-6,
                "Oversized StandRotationPacket step clamped to MAX_STEP_PER_PACKET");

        ClassNode standRotCn = readClassNode(cl, "net/arna/jcraft/common/network/c2s/StandRotationPacket.class");
        assertTrue(anyMethodCallsName(standRotCn, "isFinite") && anyMethodCallsName(standRotCn, "queue")
                        && anyMethodCallsName(standRotCn, "move") && anyMethodCallsName(standRotCn, "noCollision"),
                "StandRotationPacket must validate finite values, queue on server, and enforce collision checks");

        // 3. Thread queueing & FakePlayer removal across packets
        ClassNode remoteInteractCn = readClassNode(cl, "net/arna/jcraft/common/network/RemoteStandInteractPacket.class");
        assertTrue(methodCallsName(remoteInteractCn, "handle", "queue"),
                "RemoteStandInteractPacket.handle must queue work onto server thread");
        assertTrue(anyMethodCallsName(remoteInteractCn, "mayInteract"),
                "RemoteStandInteractPacket must validate level.mayInteract");
        assertTrue(!anyMethodReferencesOwnerOrField(remoteInteractCn, null, "FakePlayer"),
                "RemoteStandInteractPacket must not use FakePlayer");

        for (String queuedPacket : List.of(
                "net/arna/jcraft/common/network/c2s/CooldownCancelPacket.class",
                "net/arna/jcraft/common/network/c2s/ConfigUpdatePacket.class",
                "net/arna/jcraft/common/network/c2s/VariantInputPacket.class",
                "net/arna/jcraft/common/network/c2s/MenuCallPacket.class")) {
            ClassNode pCn = readClassNode(cl, queuedPacket);
            assertTrue(methodCallsName(pCn, "handle", "queue"),
                    queuedPacket + ".handle must queue work via context.queue");
        }

        ClassNode gravChCn = readClassNode(cl, "net/arna/jcraft/common/gravity/util/GravityChannel.class");
        assertTrue(anyMethodCallsName(gravChCn, "queue") && methodCallsName(gravChCn, "receiveFromClient", "execute"),
                "GravityChannel must queue registerServerReceiver via context.queue and receiveFromClient via server.execute");

        for (int badSize : new int[]{-1, 1000}) {
            var badGravBuf = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
            badGravBuf.writeInt(badSize);
            boolean threw = false;
            try {
                new net.arna.jcraft.common.gravity.util.packet.OverwriteGravityPacket(badGravBuf);
            } catch (IllegalArgumentException expected) {
                threw = true;
            } finally {
                badGravBuf.release();
            }
            assertTrue(threw, "OverwriteGravityPacket must reject invalid listSize=" + badSize);
        }

        ClassNode boundSoundCn = readClassNode(cl, "net/arna/jcraft/client/sound/BoundSoundClient.class");
        assertTrue(methodCallsName(boundSoundCn, "onBoundSoundPacket", "execute"),
                "BoundSoundClient.onBoundSoundPacket must dispatch to client.execute");
        assertTrue(!methodCallsName(boundSoundCn, "onBoundSoundPacket", "getEntity"),
                "BoundSoundClient.onBoundSoundPacket must not call Level.getEntity off the client thread");

        // 4. Pilot Mode, Pose Taunt & Origin anti-exploit checks
        ClassNode standEntityCn = readClassNode(cl, "net/arna/jcraft/api/stand/StandEntity.class");
        assertTrue(!anyMethodReferencesOwnerOrField(standEntityCn, "tick", "RESISTANCE"),
                "StandEntity.tick must not grant Resistance to piloted user");
        assertTrue(methodCallsName(standEntityCn, "togglePilotMode", "isSpectator")
                        && methodCallsName(standEntityCn, "togglePilotMode", "canAct"),
                "StandEntity.togglePilotMode must require !isSpectator() && canAct()");

        ClassNode remoteToggleCn = readClassNode(cl, "net/arna/jcraft/common/network/c2s/RemoteControlTogglePacket.class");
        assertTrue(methodCallsName(remoteToggleCn, "toggleForPlayer", "isSpectator")
                        && methodCallsName(remoteToggleCn, "toggleForPlayer", "canAct"),
                "RemoteControlTogglePacket.toggleForPlayer must require !isSpectator() && canAct()");

        ClassNode poseTauntCn = readClassNode(cl, "net/arna/jcraft/common/network/c2s/PoseTauntPacket.class");
        assertTrue(anyMethodReferencesOwnerOrField(poseTauntCn, "canExecuteTaunt", "SURVIVAL_CDC")
                        && anyMethodReferencesOwnerOrField(poseTauntCn, "canExecuteTaunt", "UNIVERSAL_ABILITIES")
                        && anyMethodReferencesOwnerOrField(poseTauntCn, "canExecuteTaunt", "DAZED")
                        && methodCallsName(poseTauntCn, "canExecuteTaunt", "isSpectator"),
                "PoseTauntPacket.canExecuteTaunt must gate by SURVIVAL_CDC, UNIVERSAL_ABILITIES, !DAZED, and !isSpectator()");

        assertEquals(net.arna.jcraft.common.util.CooldownType.STAND_BARRAGE,
                net.arna.jcraft.common.stand.OriginSkillCatalog.resolveBoundCooldownType(
                        net.arna.jcraft.api.attack.enums.MoveClass.LIGHT,
                        net.arna.jcraft.api.attack.enums.MoveClass.BARRAGE,
                        net.arna.jcraft.common.util.CooldownType.STAND_BARRAGE),
                "OriginSkillCatalog must preserve non-resettable STAND_BARRAGE cooldown when rebound to LIGHT");
        assertEquals(net.arna.jcraft.common.util.CooldownType.STAND_ULTIMATE,
                net.arna.jcraft.common.stand.OriginSkillCatalog.resolveBoundCooldownType(
                        net.arna.jcraft.api.attack.enums.MoveClass.SPECIAL1,
                        net.arna.jcraft.api.attack.enums.MoveClass.ULTIMATE,
                        net.arna.jcraft.common.util.CooldownType.STAND_ULTIMATE),
                "OriginSkillCatalog must preserve STAND_ULTIMATE cooldown when rebound to SPECIAL1");
        assertEquals(net.arna.jcraft.common.util.CooldownType.DASH,
                net.arna.jcraft.common.stand.OriginSkillCatalog.resolveBoundCooldownType(
                        net.arna.jcraft.api.attack.enums.MoveClass.SPECIAL2,
                        net.arna.jcraft.api.attack.enums.MoveClass.UTILITY,
                        net.arna.jcraft.common.util.CooldownType.DASH),
                "OriginSkillCatalog must preserve non-resettable DASH cooldown when rebound");
        assertEquals(net.arna.jcraft.common.util.CooldownType.STAND_SP1,
                net.arna.jcraft.common.stand.OriginSkillCatalog.resolveBoundCooldownType(
                        net.arna.jcraft.api.attack.enums.MoveClass.SPECIAL1,
                        net.arna.jcraft.api.attack.enums.MoveClass.LIGHT,
                        net.arna.jcraft.common.util.CooldownType.STAND_LIGHT),
                "OriginSkillCatalog remaps resettable cooldowns to target slot's default cooldown");
        assertEquals(null,
                net.arna.jcraft.common.stand.OriginSkillCatalog.resolveBoundCooldownType(
                        net.arna.jcraft.api.attack.enums.MoveClass.SPECIAL1,
                        net.arna.jcraft.api.attack.enums.MoveClass.LIGHT,
                        null),
                "OriginSkillCatalog preserves null cooldownType");

        ClassNode originEntityCn = readClassNode(cl, "net/arna/jcraft/common/entity/stand/OriginEntity.class");
        assertTrue(methodCallsName(originEntityCn, "rebuildLoadoutFromUser", "resolveBoundCooldownType"),
                "OriginEntity.rebuildLoadoutFromUser must call resolveBoundCooldownType");

        String catalogSrc = Files.readString(
                Path.of("src/main/java/net/arna/jcraft/common/stand/OriginSkillCatalog.java"), StandardCharsets.UTF_8);
        String loadoutSrc = Files.readString(
                Path.of("src/main/java/net/arna/jcraft/common/network/c2s/OriginLoadoutPacket.java"), StandardCharsets.UTF_8);
        assertTrue(!catalogSrc.contains("maxUltimates > 0") && catalogSrc.contains("maxUltimates >= 0"),
                "OriginSkillCatalog must enforce maxUltimates >= 0");
        assertTrue(!loadoutSrc.contains("maxUltimates > 0") && loadoutSrc.contains("maxUltimates >= 0"),
                "OriginLoadoutPacket must enforce maxUltimates >= 0");

        // 5. C-Moon GravityShift stop() NPE fix & radial attract/repulse vector directions
        var gravShift = new net.arna.jcraft.common.component.impl.CommonGravityShiftComponentImpl(null) {};
        gravShift.startRadial();
        gravShift.stop();
        var gravTag = new net.minecraft.nbt.CompoundTag();
        gravShift.writeToNbt(gravTag);
        assertEquals(0, gravTag.getIntOr("Type", -1),
                "CommonGravityShiftComponentImpl.stop() must reset type to ShiftType.NONE (ordinal 0) without NPE");

        Vec3 attractDelta = net.arna.jcraft.common.component.impl.CommonGravityShiftComponentImpl
                .computeRadialVelocityDelta(new Vec3(0, 0, 0), new Vec3(10, 0, 0), true);
        assertTrue(attractDelta.x < 0.0, "RADIAL_ATTRACT velocity must pull entity toward user (negative X)");
        Vec3 repulseDelta = net.arna.jcraft.common.component.impl.CommonGravityShiftComponentImpl
                .computeRadialVelocityDelta(new Vec3(0, 0, 0), new Vec3(10, 0, 0), false);
        assertTrue(repulseDelta.x > 0.0, "RADIAL_REPULSE velocity must push entity away from user (positive X)");

        Vec3 attractParticle = net.arna.jcraft.common.component.impl.CommonGravityShiftComponentImpl
                .computeRadialParticleVelocity(new Vec3(0, 0, 0), new Vec3(10, 0, 0), true);
        assertTrue(attractParticle.x < 0.0, "RADIAL_ATTRACT particle velocity must stream inward toward user");
        Vec3 repulseParticle = net.arna.jcraft.common.component.impl.CommonGravityShiftComponentImpl
                .computeRadialParticleVelocity(new Vec3(0, 0, 0), new Vec3(10, 0, 0), false);
        assertTrue(repulseParticle.x > 0.0, "RADIAL_REPULSE particle velocity must stream outward away from user");
    }

    @Test
    void verifyP2PolishContentAndOptimization() throws Exception {
        ClassLoader cl = JCraft263ValidationTest.class.getClassLoader();

        // 1. UI Polish: Radial Wheel (6+ dynamic skins, Arsenal pill, hold threshold, scaled radius), Config/Guide (no init() on scroll), Modular Origin Arsenal views
        String radialSrc = Files.readString(
                Path.of("src/main/java/net/arna/jcraft/client/gui/screen/JoJoRadialWheelScreen.java"), StandardCharsets.UTF_8);
        assertTrue(radialSrc.contains("HOLD_THRESHOLD_MS"), "JoJoRadialWheelScreen must define HOLD_THRESHOLD_MS");
        assertTrue(radialSrc.contains("computeScaledRadius"), "JoJoRadialWheelScreen must compute viewport-scaled radius");
        assertTrue(radialSrc.contains("open_arsenal"), "JoJoRadialWheelScreen must support clicking Origin Arsenal pill");
        assertTrue(radialSrc.contains("RadialMenuActionPacket.sendSkin"), "JoJoRadialWheelScreen must support 6+ dynamic skins");

        String guideSrc = Files.readString(
                Path.of("src/main/java/net/arna/jcraft/client/gui/screen/StandGuideScreen.java"), StandardCharsets.UTF_8);
        assertTrue(guideSrc.contains("updateScrollButtons"), "StandGuideScreen must update scroll state without rebuilding Screen via init()");
        ClassNode guideCn = readClassNode(cl, "net/arna/jcraft/client/gui/screen/StandGuideScreen.class");
        assertTrue(!methodCallsName(guideCn, "scrollBy", "init"),
                "StandGuideScreen.scrollBy must not call init()");

        String configSrc = Files.readString(
                Path.of("src/main/java/net/arna/jcraft/client/gui/screen/JCraftConfigScreen.java"), StandardCharsets.UTF_8);
        assertTrue(configSrc.contains("rebuildRowWidgets"), "JCraftConfigScreen must rebuild row widgets without calling init()");
        ClassNode configCn = readClassNode(cl, "net/arna/jcraft/client/gui/screen/JCraftConfigScreen.class");
        assertTrue(!methodCallsName(configCn, "scrollRows", "init"),
                "JCraftConfigScreen.scrollRows must not call init()");

        for (String uiClass : List.of(
                "net/arna/jcraft/client/gui/screen/origin/OriginArsenalUi.class",
                "net/arna/jcraft/client/gui/screen/origin/OriginSkillsTabView.class",
                "net/arna/jcraft/client/gui/screen/origin/OriginStudioTabView.class",
                "net/arna/jcraft/client/gui/screen/origin/OriginProfilesTabView.class")) {
            assertTrue(cl.getResource(uiClass) != null, "Modular Origin UI class must exist: " + uiClass);
        }

        // 2. Translations: pt_br completeness & jcraft.radial.open_arsenal
        JsonObject enJson = parseJsonObject(RESOURCES_ROOT.resolve("assets/jcraft/lang/en_us.json"));
        JsonObject ptJson = parseJsonObject(RESOURCES_ROOT.resolve("assets/jcraft/lang/pt_br.json"));
        assertTrue(enJson.has("jcraft.radial.open_arsenal") && ptJson.has("jcraft.radial.open_arsenal"),
                "Both en_us.json and pt_br.json must define jcraft.radial.open_arsenal");
        assertEquals(enJson.keySet(), ptJson.keySet(), "en_us.json and pt_br.json must have 100% key parity");
        int identicalCount = 0;
        for (String key : enJson.keySet()) {
            if (Objects.equals(enJson.get(key).getAsString(), ptJson.get(key).getAsString())) {
                identicalCount++;
            }
        }
        assertTrue(identicalCount <= 150, "pt_br.json must translate nearly all strings (only proper names remain identical), got identical=" + identicalCount);

        // 3. Orphan OGG removal & Compacted Animation JSON validation via real AzureLib deserializer
        for (String orphan : List.of(
                "goldexperience/heal2.ogg", "goldexperience/lifegive.ogg", "killerqueen/coin.ogg",
                "kingcrimson/barrage_unused.ogg", "kingcrimson/donut_hit.ogg", "kingcrimson/eye_chop_hit.ogg",
                "madeinheaven/slice.ogg", "starplatinum/theworld.ogg", "theworld/desummon.ogg",
                "theworldoverheaven/owarida.ogg")) {
            assertTrue(!Files.exists(RESOURCES_ROOT.resolve("assets/jcraft/sounds/stands/" + orphan)),
                    "Orphan sound must have been deleted: " + orphan);
        }

        Path originAnimPath = RESOURCES_ROOT.resolve("assets/jcraft/animations/origin.animation.json");
        Path specAnimPath = RESOURCES_ROOT.resolve("assets/jcraft/animations/spec/spec_user.animation.json");
        assertTrue(Files.size(originAnimPath) < 1_000_000L, "Compacted origin.animation.json must be < 1 MB");
        assertTrue(Files.size(specAnimPath) < 1_000_000L, "Compacted spec_user.animation.json must be < 1 MB");

        JsonObject originAnimRoot = parseJsonObject(originAnimPath);
        JsonObject specAnimRoot = parseJsonObject(specAnimPath);
        var originBaked = mod.azure.azurelib.util.JsonUtil.GEO_GSON.fromJson(
                originAnimRoot, mod.azure.azurelib.animation.primitive.AzBakedAnimations.class);
        var specBaked = mod.azure.azurelib.util.JsonUtil.GEO_GSON.fromJson(
                specAnimRoot, mod.azure.azurelib.animation.primitive.AzBakedAnimations.class);
        assertEquals(21, originBaked.animations().size(), "AzureLib must bake all 21 Origin animations");
        assertEquals(71, specBaked.animations().size(), "AzureLib must bake all 71 SpecUser animations");

        // 4. RenderPearl 26.3 Dynamic UBO shaders
        assertTrue(cl.getResource("net/arna/jcraft/mixin/client/PostPassMixin.class") != null, "PostPassMixin class must exist");
        assertTrue(cl.getResource("net/arna/jcraft/client/rendering/handler/JPostEffectUniforms.class") != null, "JPostEffectUniforms class must exist");
        for (String block : List.of("ZaWarudoConfig", "TimeEraseConfig", "ColorShiftConfig", "BtdConfig")) {
            int size = net.arna.jcraft.client.rendering.handler.JPostEffectUniforms.computeBlockSize(block);
            assertTrue(size > 0 && size % 16 == 0, "Dynamic UBO block size must be positive & 16-byte aligned for " + block + ", got " + size);
        }
        assertTrue(net.arna.jcraft.client.rendering.handler.RangerFocusShaderHandler.INSTANCE.getFade() >= 0.0f,
                "RangerFocusShaderHandler.getFade() must be accessible");
        for (String name : List.of("za_warudo", "time_erase", "color_shift", "bites_the_dust")) {
            String peJson = Files.readString(RESOURCES_ROOT.resolve("assets/jcraft/post_effect/" + name + ".json"), StandardCharsets.UTF_8);
            String fsh = Files.readString(RESOURCES_ROOT.resolve("assets/jcraft/shaders/post/" + name + ".fsh"), StandardCharsets.UTF_8);
            for (String u : List.of("Radius", "Time", "TintColor")) {
                assertTrue(peJson.contains("\"" + u + "\""), "post_effect/" + name + ".json must declare uniform " + u);
                assertTrue(fsh.contains(u), "shaders/post/" + name + ".fsh must declare/use uniform " + u);
            }
        }
    }

    @Test
    void verifyPilotPolishAndOriginBorrowedAnimations() throws Exception {
        ClassLoader cl = JCraft263ValidationTest.class.getClassLoader();

        // 1. Pilot Mode S2C reconciliation packet registration & client handler
        assertTrue(cl.getResource("net/arna/jcraft/common/network/s2c/StandPilotSyncPacket.class") != null,
                "StandPilotSyncPacket.class must exist");
        ClassNode pktRegCn = readClassNode(cl, "net/arna/jcraft/api/registry/JPacketRegistry.class");
        assertTrue(pktRegCn.fields.stream().anyMatch(f -> "S2C_STAND_PILOT_SYNC".equals(f.name)),
                "JPacketRegistry must declare S2C_STAND_PILOT_SYNC");
        ClassNode jcraftCn = readClassNode(cl, "net/arna/jcraft/JCraft.class");
        assertTrue(anyMethodReferencesOwnerOrField(jcraftCn, "init", "S2C_STAND_PILOT_SYNC"),
                "JCraft.init must pre-register S2C_STAND_PILOT_SYNC");
        ClassNode clientPktCn = readClassNode(cl, "net/arna/jcraft/client/net/ClientPacketHandler.class");
        assertTrue(anyMethodReferencesOwnerOrField(clientPktCn, "init", "S2C_STAND_PILOT_SYNC")
                        && methodCallsName(clientPktCn, "handleStandPilotSync", "execute")
                        && !methodCallsName(clientPktCn, "handleStandPilotSync", "getEntity"),
                "ClientPacketHandler must register and dispatch S2C_STAND_PILOT_SYNC onto client.execute");

        // 2. StandEntity & StandRotationPacket pilot sync, bounds AABB fix, 3D aim, and ult/move edge cases
        ClassNode standEntityCn = readClassNode(cl, "net/arna/jcraft/api/stand/StandEntity.class");
        assertTrue(standEntityCn.methods.stream().anyMatch(m -> "getAimLookAngle".equals(m.name)),
                "StandEntity must declare getAimLookAngle()");
        assertTrue(standEntityCn.methods.stream().anyMatch(m -> "sendPilotSync".equals(m.name)),
                "StandEntity must declare sendPilotSync(boolean)");
        assertTrue(!methodCallsName(standEntityCn, "tick", "setPosRaw"),
                "StandEntity.tick must use setPos (not setPosRaw) when clamping maxRange");

        ClassNode standRotCn = readClassNode(cl, "net/arna/jcraft/common/network/c2s/StandRotationPacket.class");
        assertTrue(anyMethodCallsName(standRotCn, "sendPilotSync"),
                "StandRotationPacket must reconcile diverged positions via sendPilotSync");

        ClassNode simpleAtkCn = readClassNode(cl, "net/arna/jcraft/api/attack/moves/AbstractSimpleAttack.class");
        assertTrue(methodCallsName(simpleAtkCn, "getAimDirection", "getAimLookAngle"),
                "AbstractSimpleAttack.getAimDirection must use StandEntity.getAimLookAngle in Pilot Mode");

        ClassNode chargeAtkCn = readClassNode(cl, "net/arna/jcraft/api/attack/moves/AbstractChargeAttack.class");
        assertTrue(methodCallsName(chargeAtkCn, "prepDetachmentMove", "isRemote"),
                "AbstractChargeAttack.prepDetachmentMove must not snap piloted Stand back to user");

        ClassNode counterAtkCn = readClassNode(cl, "net/arna/jcraft/api/attack/moves/AbstractCounterAttack.class");
        assertTrue(methodCallsName(counterAtkCn, "perform", "isRemote"),
                "AbstractCounterAttack.perform must preserve pilot mode state");

        ClassNode timeEraseCn = readClassNode(cl, "net/arna/jcraft/common/attack/moves/kingcrimson/TimeEraseMove.class");
        assertTrue(anyMethodCallsName(timeEraseCn, "refreshDimensions"),
                "TimeEraseMove must restore user dimensions when Time Erase ends");

        ClassNode localPlayerMixinCn = readClassNode(cl, "net/arna/jcraft/mixin/client/LocalPlayerMixin.class");
        assertTrue(methodCallsName(localPlayerMixinCn, "jcraft$disableSpaceDoubleTapWhenCreaming", "isControlling"),
                "LocalPlayerMixin must prevent double-tap Space flight toggle while piloting");

        // 3. Origin dynamic borrowed skill animations & unique barrage preservation
        var specOnce = net.arna.jcraft.common.stand.OriginSkillCatalog.BorrowedAnimSpec.parse(
                "@borrow:star_platinum|animation.star_platinum.star_finger|O");
        assertTrue(specOnce != null
                        && "star_platinum".equals(specOnce.standPath())
                        && "animation.star_platinum.star_finger".equals(specOnce.clipName())
                        && !specOnce.looping(),
                "BorrowedAnimSpec must parse PLAY_ONCE specs");
        assertEquals("@borrow:star_platinum|animation.star_platinum.star_finger|O", specOnce.encode());

        var specLoop = net.arna.jcraft.common.stand.OriginSkillCatalog.BorrowedAnimSpec.parse(
                "@borrow:the_world|animation.theworld.charge|L");
        assertTrue(specLoop != null && specLoop.looping(), "BorrowedAnimSpec must parse LOOP specs");
        assertTrue(net.arna.jcraft.common.stand.OriginSkillCatalog.BorrowedAnimSpec.parse("idle") == null
                        && net.arna.jcraft.common.stand.OriginSkillCatalog.BorrowedAnimSpec.parse("@borrow:metallica|clip|O") == null,
                "BorrowedAnimSpec must reject native/non-humanoid animation strings");

        assertEquals(23, net.arna.jcraft.common.stand.OriginSkillCatalog.HUMANOID_ANIM_STANDS.size(),
                "HUMANOID_ANIM_STANDS must cover all 23 humanoid Stands");
        for (String standPath : net.arna.jcraft.common.stand.OriginSkillCatalog.HUMANOID_ANIM_STANDS) {
            assertTrue(Files.exists(RESOURCES_ROOT.resolve("assets/jcraft/animations/" + standPath + ".animation.json")),
                    "Humanoid animation JSON must exist for: " + standPath);
        }
        for (String excluded : List.of("origin", "metallica", "aerosmith", "the_fool", "horus", "mandom", "the_sun")) {
            assertFalse(net.arna.jcraft.common.stand.OriginSkillCatalog.HUMANOID_ANIM_STANDS.contains(excluded),
                    "Non-humanoid / self stand must be excluded: " + excluded);
        }

        final class DummyMove extends net.arna.jcraft.api.attack.moves.AbstractMove<DummyMove, net.arna.jcraft.common.entity.stand.OriginEntity> {
            DummyMove() { super(0, 4, 8, 1.0f); }
            @Override public net.arna.jcraft.api.attack.MoveType<DummyMove> getMoveType() { return null; }
            @Override public java.util.Set<net.minecraft.world.entity.LivingEntity> perform(
                    net.arna.jcraft.common.entity.stand.OriginEntity a, net.minecraft.world.entity.LivingEntity u) { return java.util.Set.of(); }
            @Override protected DummyMove getThis() { return this; }
            @Override public DummyMove copy() { return new DummyMove(); }
        }
        var sampleMove = new DummyMove();

        var spHeavy = net.arna.jcraft.common.stand.OriginSkillCatalog.buildBorrowedAnimSpec(
                net.minecraft.resources.Identifier.fromNamespaceAndPath("jcraft", "star_platinum"),
                "animation.star_platinum.heavy",
                false,
                sampleMove);
        assertTrue(spHeavy != null
                        && "star_platinum".equals(spHeavy.standPath())
                        && "animation.star_platinum.heavy".equals(spHeavy.clipName())
                        && !spHeavy.looping(),
                "buildBorrowedAnimSpec must build PLAY_ONCE spec for Star Platinum heavy");

        var twCharge = net.arna.jcraft.common.stand.OriginSkillCatalog.buildBorrowedAnimSpec(
                net.minecraft.resources.Identifier.fromNamespaceAndPath("jcraft", "the_world"),
                "animation.theworld.charge",
                true,
                sampleMove);
        assertTrue(twCharge != null && twCharge.looping(),
                "buildBorrowedAnimSpec must preserve LOOP flag");

        assertTrue(net.arna.jcraft.common.stand.OriginSkillCatalog.buildBorrowedAnimSpec(
                        net.minecraft.resources.Identifier.fromNamespaceAndPath("jcraft", "origin"),
                        "heavy",
                        false,
                        sampleMove) == null,
                "buildBorrowedAnimSpec must return null for Origin's own skills");
        assertTrue(net.arna.jcraft.common.stand.OriginSkillCatalog.buildBorrowedAnimSpec(
                        net.minecraft.resources.Identifier.fromNamespaceAndPath("jcraft", "metallica"),
                        "animation.metallica.cleave",
                        false,
                        sampleMove) == null,
                "buildBorrowedAnimSpec must return null for non-humanoid Metallica");
        assertTrue(net.arna.jcraft.common.stand.OriginSkillCatalog.buildBorrowedAnimSpec(
                        net.minecraft.resources.Identifier.fromNamespaceAndPath("jcraft", "star_platinum_the_world"),
                        "animation.sptw.idle",
                        true,
                        sampleMove) == null,
                "buildBorrowedAnimSpec must reject prefixed idle clips");
        assertTrue(net.arna.jcraft.common.stand.OriginSkillCatalog.buildBorrowedAnimSpec(
                        net.minecraft.resources.Identifier.fromNamespaceAndPath("jcraft", "star_platinum"),
                        "idle",
                        true,
                        sampleMove) == null,
                "buildBorrowedAnimSpec must reject bare idle clips");
        assertTrue(net.arna.jcraft.common.stand.OriginSkillCatalog.buildBorrowedAnimSpec(
                        net.minecraft.resources.Identifier.fromNamespaceAndPath("jcraft", "the_world"),
                        "animation.theworld.block",
                        true,
                        sampleMove) == null,
                "buildBorrowedAnimSpec must reject block clips");
        assertTrue(net.arna.jcraft.common.stand.OriginSkillCatalog.buildBorrowedAnimSpec(
                        net.minecraft.resources.Identifier.fromNamespaceAndPath("jcraft", "star_platinum"),
                        "   ",
                        false,
                        sampleMove) == null,
                "buildBorrowedAnimSpec must reject blank clip names");

        ClassNode catalogCn = readClassNode(cl, "net/arna/jcraft/common/stand/OriginSkillCatalog.class");
        assertTrue(anyMethodReferencesOwnerOrField(catalogCn, "extractBorrowedAnim", "AbstractBarrageAttack")
                        && anyMethodReferencesOwnerOrField(catalogCn, "extractBorrowedAnim", "AzControllerPlayAnimationSequenceAction")
                        && methodCallsName(catalogCn, "extractBorrowedAnim", "buildBorrowedAnimSpec")
                        && anyMethodReferencesOwnerOrField(catalogCn, "pickAnimState", "AbstractBarrageAttack"),
                "OriginSkillCatalog must extract AzCommand sequence clips via buildBorrowedAnimSpec and reject AbstractBarrageAttack");
        ClassNode originEntityCn = readClassNode(cl, "net/arna/jcraft/common/entity/stand/OriginEntity.class");
        assertTrue(anyMethodReferencesOwnerOrField(originEntityCn, "setMove", "AbstractBarrageAttack")
                        && methodCallsName(originEntityCn, "setMove", "setBorrowedAnim")
                        && methodCallsName(originEntityCn, "rebuildLoadoutFromUser", "registerBorrowedAnimsForTree"),
                "OriginEntity must register borrowed anims per tree, set BORROWED_ANIM in setMove, and preserve Origin's unique barrage");

        ClassNode originAnimCn = readClassNode(cl, "net/arna/jcraft/client/renderer/entity/stands/OriginRenderer$OriginAnimator.class");
        assertTrue(originAnimCn.methods.stream().anyMatch(m -> "getAnimation".equals(m.name))
                        && originAnimCn.methods.stream().anyMatch(m -> "setCustomAnimations".equals(m.name)),
                "OriginRenderer$OriginAnimator must override getAnimation and setCustomAnimations");

        String originGeoRaw = Files.readString(RESOURCES_ROOT.resolve("assets/jcraft/geo/origin.geo.json"), StandardCharsets.UTF_8);
        assertTrue(originGeoRaw.contains("\"bipedHandRight\"") && originGeoRaw.contains("\"bipedHandLeft\""),
                "origin.geo.json must define bipedHandRight and bipedHandLeft locators");
    }

    @Test
    void verifyOriginStudioFirstPersonHudAudioAndAdvancements() throws Exception {
        ClassLoader cl = JCraft263ValidationTest.class.getClassLoader();

        // 1. 3D Studio crash fix: preview entity ID assignment & empty hand item guard
        ClassNode arsenalCn = readClassNode(cl, "net/arna/jcraft/client/gui/screen/OriginArsenalScreen.class");
        assertTrue(methodCallsName(arsenalCn, "ensurePreviewEntity", "setId"),
                "OriginArsenalScreen.ensurePreviewEntity must assign a preview entity ID via setId");
        ClassNode handLayerCn = readClassNode(cl, "net/arna/jcraft/client/renderer/entity/AbstractEntityRenderer$HandItemsRenderLayer.class");
        assertTrue(methodCallsName(handLayerCn, "itemStackForBone", "isEmpty"),
                "HandItemsRenderLayer.itemStackForBone must return null for ItemStack.EMPTY");

        // 2. Origin first-person barrage & combat visibility (AzureLib boneRenderOverride + renderRecursively)
        ClassNode originRendererCn = readClassNode(cl, "net/arna/jcraft/client/renderer/entity/stands/OriginRenderer.class");
        assertTrue(originRendererCn.methods.stream().anyMatch(m -> "isLocalFirstPerson".equals(m.name))
                        && originRendererCn.methods.stream().anyMatch(m -> "isLocalFirstPersonBarrage".equals(m.name)),
                "OriginRenderer must expose isLocalFirstPerson and isLocalFirstPersonBarrage helpers");
        ClassNode originModelRendererCn = readClassNode(cl, "net/arna/jcraft/client/renderer/entity/stands/OriginRenderer$OriginModelRenderer.class");
        assertTrue(methodCallsName(originModelRendererCn, "boneRenderOverride", "isLocalFirstPersonBarrage")
                        && methodCallsName(originModelRendererCn, "renderRecursively", "isLocalFirstPersonBarrage"),
                "OriginRenderer$OriginModelRenderer must suppress obstructive bones via boneRenderOverride and handle phantom alpha in renderRecursively");
        ClassNode originEntityCn = readClassNode(cl, "net/arna/jcraft/common/entity/stand/OriginEntity.class");
        assertTrue(originEntityCn.methods.stream().anyMatch(m -> "setLocalFirstPersonPredicate".equals(m.name)),
                "OriginEntity must declare setLocalFirstPersonPredicate for server-safe first-person particle filtering");
        ClassNode clientInitCn = readClassNode(cl, "net/arna/jcraft/client/JCraftClient.class");
        assertTrue(methodCallsName(clientInitCn, "init", "setLocalFirstPersonPredicate")
                        && anyMethodCallsName(clientInitCn, "tick"),
                "JCraftClient.init must register OriginEntity's local first-person predicate and OriginPendingLoadoutManager");

        // 3. Ability HUD real cooldown resolution & 9th TOSS slot for Origin
        ClassNode hudCn = readClassNode(cl, "net/arna/jcraft/client/gui/hud/JCraftAbilityHud.class");
        assertTrue(methodCallsName(hudCn, "resolveStandSlot", "resolveBoundCooldownType")
                        && methodCallsName(hudCn, "resolveStandSlot", "getCooldownType")
                        && anyMethodReferencesOwnerOrField(hudCn, null, "STAND_TOSS"),
                "JCraftAbilityHud must resolve bound/entry cooldown types and include Origin's 9th TOSS slot");
        ClassNode resolvedSlotCn = readClassNode(cl, "net/arna/jcraft/client/gui/hud/JCraftAbilityHud$ResolvedSlot.class");
        assertTrue(resolvedSlotCn.fields.stream().anyMatch(f -> "cooldownType".equals(f.name))
                        && resolvedSlotCn.fields.stream().anyMatch(f -> "keybindType".equals(f.name)),
                "JCraftAbilityHud$ResolvedSlot must separate queried cooldownType from keybindType");

        // 4. Targeted Barrage sound cancellation without wildcard SoundSource.PLAYERS stop
        ClassNode mainBarrageCn = readClassNode(cl, "net/arna/jcraft/common/attack/moves/shared/MainBarrageAttack.class");
        assertFalse(mainBarrageCn.methods.stream().anyMatch(m -> "onUserMoveInput".equals(m.name)),
                "MainBarrageAttack must not duplicate AbstractBarrageAttack.onUserMoveInput");
        ClassNode barrageCn = readClassNode(cl, "net/arna/jcraft/api/attack/moves/AbstractBarrageAttack.class");
        assertFalse(anyMethodReferencesOwnerOrField(barrageCn, null, "PLAYERS"),
                "AbstractBarrageAttack must not send wildcard ClientboundStopSoundPacket(null, SoundSource.PLAYERS)");
        assertTrue(methodCallsName(barrageCn, "sendStopUnboundSoundsTo", "location"),
                "AbstractBarrageAttack must stop only the specific barrage sound event");
        ClassNode jspecCn = readClassNode(cl, "net/arna/jcraft/api/spec/JSpec.class");
        assertTrue(methodCallsName(jspecCn, "cancelMove", "setCurrentMove"),
                "JSpec.cancelMove must invoke setCurrentMove(null) so onDeactivate stops bound sounds");

        // 5. Collector advancements Roundabout (30/30 Stands) & Legado (5/5 Specs)
        JsonObject allStandsJson = JsonParser.parseString(
                Files.readString(RESOURCES_ROOT.resolve("data/jcraft/advancement/obtain_all_stands.json"), StandardCharsets.UTF_8))
                .getAsJsonObject();
        JsonObject standCriteria = allStandsJson.getAsJsonObject("criteria");
        JsonArray standReqs = allStandsJson.getAsJsonArray("requirements");
        assertEquals(30, standCriteria.size(), "obtain_all_stands must list all 30 obtainable Stands");
        assertEquals(30, standReqs.size(), "obtain_all_stands must require all 30 obtainable Stands");
        assertTrue(standCriteria.has("has_origin") && standCriteria.has("has_crazy_diamond") && standCriteria.has("has_chariot_requiem"),
                "obtain_all_stands must include origin, crazy_diamond, and chariot_requiem");

        JsonObject allSpecsJson = JsonParser.parseString(
                Files.readString(RESOURCES_ROOT.resolve("data/jcraft/advancement/obtain_all_specs.json"), StandardCharsets.UTF_8))
                .getAsJsonObject();
        JsonObject specCriteria = allSpecsJson.getAsJsonObject("criteria");
        JsonArray specReqs = allSpecsJson.getAsJsonArray("requirements");
        assertEquals(5, specCriteria.size(), "obtain_all_specs must list all 5 obtainable Specs");
        assertEquals(5, specReqs.size(), "obtain_all_specs must require all 5 obtainable Specs");
        assertTrue(specCriteria.has("has_ranger"),
                "obtain_all_specs must include ranger");

        // 6. Origin Timestop Config, Abyssal Warp Ult Unlock, and Arsenal Pending Queue
        ClassNode serverCfgCn = readClassNode(cl, "net/arna/jcraft/common/config/JServerConfig.class");
        assertTrue(serverCfgCn.fields.stream().anyMatch(f -> "ORIGIN_TIME_STOP_DURATION".equals(f.name)),
                "JServerConfig must declare ORIGIN_TIME_STOP_DURATION");
        var cfgClinit = serverCfgCn.methods.stream().filter(m -> "<clinit>".equals(m.name)).findFirst().orElseThrow();
        int prevInt = -1, prevPrevInt = -1;
        Integer originTsDefault = null, originTsMin = null;
        for (var insn = cfgClinit.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            if (insn.getOpcode() == org.objectweb.asm.Opcodes.ICONST_0) {
                prevPrevInt = prevInt;
                prevInt = 0;
            } else if (insn instanceof org.objectweb.asm.tree.IntInsnNode iin && iin.getOpcode() == org.objectweb.asm.Opcodes.BIPUSH) {
                prevPrevInt = prevInt;
                prevInt = iin.operand;
            } else if (insn instanceof org.objectweb.asm.tree.FieldInsnNode fi
                    && fi.getOpcode() == org.objectweb.asm.Opcodes.PUTSTATIC
                    && "ORIGIN_TIME_STOP_DURATION".equals(fi.name)) {
                originTsDefault = prevPrevInt;
                originTsMin = prevInt;
            }
        }
        assertEquals(Integer.valueOf(100), originTsDefault, "ORIGIN_TIME_STOP_DURATION bytecode default must be 100 ticks (5s)");
        assertEquals(Integer.valueOf(0), originTsMin, "ORIGIN_TIME_STOP_DURATION bytecode min must be 0");

        JsonObject originUltJson = JsonParser.parseString(
                Files.readString(RESOURCES_ROOT.resolve("data/jcraft/movesets/stand/origin/default/ultimate/sovereign_decree.json"), StandardCharsets.UTF_8))
                .getAsJsonObject().getAsJsonObject("move");
        assertEquals("jcraft:origin_time_stop_duration", originUltJson.get("time_stop_duration").getAsString(),
                "sovereign_decree.json must reference jcraft:origin_time_stop_duration");

        JsonObject abyssalWarpJson = JsonParser.parseString(
                Files.readString(RESOURCES_ROOT.resolve("data/jcraft/movesets/stand/origin/default/utility/abyssal_warp.json"), StandardCharsets.UTF_8))
                .getAsJsonObject().getAsJsonObject("move");
        assertFalse(abyssalWarpJson.get("apply_ult_cooldown_lock").getAsBoolean(),
                "Origin abyssal_warp.json must disable apply_ult_cooldown_lock");
        var defaultTimeSkip = new net.arna.jcraft.common.attack.moves.shared.TimeSkipMove<>(180, 10.0);
        assertTrue(defaultTimeSkip.isApplyUltCooldownLock(),
                "Non-Origin TimeSkipMove instances must preserve the 3s ultimate cooldown lock by default");

        for (String langPath : List.of("assets/jcraft/lang/en_us.json", "assets/jcraft/lang/pt_br.json")) {
            JsonObject langObj = JsonParser.parseString(
                    Files.readString(RESOURCES_ROOT.resolve(langPath), StandardCharsets.UTF_8)).getAsJsonObject();
            assertTrue(langObj.has("jcraft.serverconfig.option.origin_time_stop_duration")
                            && langObj.has("jcraft.serverconfig.option.origin_time_stop_duration.tooltip")
                            && langObj.has("jcraft.origin.arsenal.locked_cooldown_detail")
                            && langObj.has("jcraft.origin.arsenal.pending_status")
                            && langObj.has("jcraft.origin.arsenal.pending_applied"),
                    langPath + " must contain Origin timestop config & Arsenal queue translations");
        }

        assertTrue(cl.getResource("net/arna/jcraft/client/gui/screen/origin/OriginPendingLoadoutManager.class") != null,
                "OriginPendingLoadoutManager.class must exist");
        assertTrue(anyMethodReferencesOwnerOrField(clientInitCn, null, "OriginPendingLoadoutManager"),
                "JCraftClient must tick OriginPendingLoadoutManager");
    }

    @Test
    void verifyOriginHardcoreSafetyVisibilityAlertAndArsenalConfirmations() throws Exception {
        ClassLoader cl = JCraft263ValidationTest.class.getClassLoader();

        // 1. Origin Time Stop windup air-hold & ConditionalFlightHandler immediate flight handoff
        ClassNode originCn = readClassNode(cl, "net/arna/jcraft/common/entity/stand/OriginEntity.class");
        assertTrue(originCn.methods.stream().anyMatch(m -> "isHoldingUserForTimeStopWindup".equals(m.name)),
                "OriginEntity must expose isHoldingUserForTimeStopWindup");
        assertTrue(originCn.methods.stream().anyMatch(m -> "isPlayerAirborneForTimeStopHold".equals(m.name)),
                "OriginEntity must expose isPlayerAirborneForTimeStopHold");

        ClassNode flightCn = readClassNode(cl, "net/arna/jcraft/api/misc/ConditionalFlightHandler.class");
        assertTrue(flightCn.methods.stream().anyMatch(m -> "engageFlightIfAllowed".equals(m.name)),
                "ConditionalFlightHandler must expose engageFlightIfAllowed");

        // 2. Origin first-person Heavy/Specials target visibility & Pilot squeeze handling
        ClassNode originRendererCn = readClassNode(cl, "net/arna/jcraft/client/renderer/entity/stands/OriginRenderer.class");
        assertTrue(originRendererCn.methods.stream().anyMatch(m -> "isLocalFirstPersonAttack".equals(m.name)),
                "OriginRenderer must expose isLocalFirstPersonAttack");
        assertTrue(originRendererCn.methods.stream().anyMatch(m -> "isPilotCameraSqueezed".equals(m.name)),
                "OriginRenderer must expose isPilotCameraSqueezed");

        // 3. Pilot camera-local non-attenuated sound alert
        ClassNode pilotCn = readClassNode(cl, "net/arna/jcraft/client/remote/StandRemoteControlHandler.class");
        assertTrue(pilotCn.methods.stream().anyMatch(m -> "isLastDangerSoundNonAttenuated".equals(m.name)),
                "StandRemoteControlHandler must expose camera-local non-attenuated alert sound state");

        // 4. Server-confirmed Arsenal queue & combat-lock feedback
        assertTrue(cl.getResource("net/arna/jcraft/common/network/s2c/OriginLoadoutFeedbackPacket.class") != null,
                "OriginLoadoutFeedbackPacket.class must exist");
        ClassNode pendingCn = readClassNode(cl, "net/arna/jcraft/client/gui/screen/origin/OriginPendingLoadoutManager.class");
        assertTrue(pendingCn.methods.stream().anyMatch(m -> "handleServerFeedback".equals(m.name)),
                "OriginPendingLoadoutManager must handle authoritative S2C server feedback");
        assertTrue(pendingCn.methods.stream().anyMatch(m -> "isAwaitingServerConfirmation".equals(m.name)),
                "OriginPendingLoadoutManager must track pending server confirmation");

        for (String langPath : List.of("assets/jcraft/lang/en_us.json", "assets/jcraft/lang/pt_br.json")) {
            JsonObject langObj = JsonParser.parseString(
                    Files.readString(RESOURCES_ROOT.resolve(langPath), StandardCharsets.UTF_8)).getAsJsonObject();
            assertTrue(langObj.has("jcraft.origin.arsenal.locked_combat_detail")
                            && langObj.has("jcraft.origin.arsenal.waiting_combat_short")
                            && langObj.has("jcraft.origin.arsenal.pending_confirming"),
                    langPath + " must contain Origin Arsenal combat-wait and confirmation translations");
        }
    }

    @Test
    void verifyOriginSingleplayerSovereignUpgradesAndBugfixes() throws Exception {
        ClassLoader cl = JCraft263ValidationTest.class.getClassLoader();

        // 1. IInversionCapable implemented on both OriginEntity and CMoonEntity, and CMoonInversionAction generalized
        assertTrue(net.arna.jcraft.api.stand.IInversionCapable.class.isAssignableFrom(
                net.arna.jcraft.common.entity.stand.OriginEntity.class),
                "OriginEntity must implement IInversionCapable");
        assertTrue(net.arna.jcraft.api.stand.IInversionCapable.class.isAssignableFrom(
                net.arna.jcraft.common.entity.stand.CMoonEntity.class),
                "CMoonEntity must implement IInversionCapable");
        ClassNode inversionActionCn = readClassNode(cl, "net/arna/jcraft/common/attack/actions/CMoonInversionAction.class");
        assertTrue(anyMethodCallsName(inversionActionCn, "addInversion"),
                "CMoonInversionAction must delegate via IInversionCapable.addInversion");

        // 2. ASM bytecode verification for Toss protection, Safe Base protection, and Origin Barrage mining
        ClassNode jutilsCn = readClassNode(cl, "net/arna/jcraft/common/util/JUtils.class");
        assertTrue(jutilsCn.methods.stream().anyMatch(m -> "isProtectedFromToss".equals(m.name)),
                "JUtils must expose isProtectedFromToss");
        ClassNode tossChargeCn = readClassNode(cl, "net/arna/jcraft/common/attack/moves/shared/TossChargeMove.class");
        assertTrue(anyMethodCallsName(tossChargeCn, "isProtectedFromToss"),
                "TossChargeMove must filter protected items via JUtils.isProtectedFromToss");
        ClassNode simpleAttackCn = readClassNode(cl, "net/arna/jcraft/api/attack/moves/AbstractSimpleAttack.class");
        assertTrue(simpleAttackCn.methods.stream().anyMatch(m -> "isProtectedFromCasualPunch".equals(m.name))
                        && methodCallsName(simpleAttackCn, "breakBlocks", "isProtectedFromCasualPunch"),
                "AbstractSimpleAttack.breakBlocks must consult isProtectedFromCasualPunch for Safe Base / interactive blocks");
        ClassNode mainBarrageCn = readClassNode(cl, "net/arna/jcraft/common/attack/moves/shared/MainBarrageAttack.class");
        assertTrue(mainBarrageCn.methods.stream().anyMatch(m -> "destroyMinedBlock".equals(m.name))
                        && methodCallsName(mainBarrageCn, "perform", "destroyMinedBlock"),
                "MainBarrageAttack.perform must mine through destroyMinedBlock for Origin loot/magnetism");

        // 3. World Sovereign preset & Sandbox independent per-slot cooldowns vs Strict 3-arg overload
        assertFalse(net.arna.jcraft.common.stand.OriginSkillCatalog.getPresets().isEmpty());
        assertEquals("world_sovereign", net.arna.jcraft.common.stand.OriginSkillCatalog.getPresets().get(0).id(),
                "First Origin Arsenal preset must be world_sovereign");
        assertEquals(net.arna.jcraft.common.util.CooldownType.STAND_ULTIMATE,
                net.arna.jcraft.common.stand.OriginSkillCatalog.resolveBoundCooldownType(
                        net.arna.jcraft.api.attack.enums.MoveClass.SPECIAL1,
                        net.arna.jcraft.api.attack.enums.MoveClass.ULTIMATE,
                        net.arna.jcraft.common.util.CooldownType.STAND_ULTIMATE),
                "Strict 3-arg resolveBoundCooldownType must preserve STAND_ULTIMATE");
        assertEquals(net.arna.jcraft.api.attack.enums.MoveClass.SPECIAL1.getDefaultCooldownType(),
                net.arna.jcraft.common.stand.OriginSkillCatalog.resolveBoundCooldownType(
                        net.arna.jcraft.api.attack.enums.MoveClass.SPECIAL1,
                        net.arna.jcraft.api.attack.enums.MoveClass.ULTIMATE,
                        net.arna.jcraft.common.util.CooldownType.STAND_ULTIMATE,
                        true),
                "4-arg Sandbox resolveBoundCooldownType must bind to target slot's independent cooldown");

        // 4. MainBarrageAttack.copy() reads baseDuration/baseStun fields so repeated copies never compound
        var copyMethod = mainBarrageCn.methods.stream()
                .filter(m -> "copy".equals(m.name) && m.desc.endsWith("MainBarrageAttack;"))
                .findFirst().orElseThrow();
        boolean readsBaseDuration = false, readsBaseStun = false, callsGetDuration = false, callsGetStun = false;
        for (var insn = copyMethod.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            if (insn instanceof org.objectweb.asm.tree.FieldInsnNode fi && insn.getOpcode() == org.objectweb.asm.Opcodes.GETFIELD) {
                if ("baseDuration".equals(fi.name)) readsBaseDuration = true;
                if ("baseStun".equals(fi.name)) readsBaseStun = true;
            } else if (insn instanceof org.objectweb.asm.tree.MethodInsnNode mi) {
                if ("getDuration".equals(mi.name)) callsGetDuration = true;
                if ("getStun".equals(mi.name)) callsGetStun = true;
            }
        }
        assertTrue(readsBaseDuration && readsBaseStun && !callsGetDuration && !callsGetStun,
                "MainBarrageAttack.copy() must use baseDuration and baseStun rather than mutated getDuration()/getStun()");

        // 5. LifeGiverAttack defaults typeToSummon non-null
        var lifeGiver = new net.arna.jcraft.common.attack.moves.goldexperience.LifeGiverAttack<>(300, 16, 25, 1.0f);
        var typeField = net.arna.jcraft.common.attack.moves.goldexperience.LifeGiverAttack.class
                .getDeclaredField("typeToSummon");
        typeField.setAccessible(true);
        assertEquals(net.arna.jcraft.common.attack.moves.goldexperience.LifeGiverAttack.LifeGiverType.SNAKE,
                typeField.get(lifeGiver),
                "LifeGiverAttack.typeToSummon must default to SNAKE to prevent Origin NPEs");

        // 6. ASM <clinit> verification of Singleplayer Sovereign defaults in JServerConfig
        ClassNode serverCfgCn = readClassNode(cl, "net/arna/jcraft/common/config/JServerConfig.class");
        var cfgClinit = serverCfgCn.methods.stream().filter(m -> "<clinit>".equals(m.name)).findFirst().orElseThrow();
        int lastInt = -1, prevLastInt = -1, prev2Int = -1;
        Integer originSandboxDefault = null;
        Integer originMaxUltsDefault = null;
        Integer miningBarrageDefault = null;
        Integer disableCombatElytraDefault = null;
        for (var insn = cfgClinit.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            int op = insn.getOpcode();
            Integer pushed = null;
            if (op == org.objectweb.asm.Opcodes.ICONST_0) pushed = 0;
            else if (op == org.objectweb.asm.Opcodes.ICONST_1) pushed = 1;
            else if (insn instanceof org.objectweb.asm.tree.IntInsnNode iin && op == org.objectweb.asm.Opcodes.BIPUSH) pushed = iin.operand;
            if (pushed != null) {
                prev2Int = prevLastInt;
                prevLastInt = lastInt;
                lastInt = pushed;
            } else if (insn instanceof org.objectweb.asm.tree.FieldInsnNode fi
                    && op == org.objectweb.asm.Opcodes.PUTSTATIC) {
                switch (fi.name) {
                    case "ORIGIN_SANDBOX_MODE" -> originSandboxDefault = lastInt;
                    case "ORIGIN_MAX_ULTIMATES" -> originMaxUltsDefault = prev2Int;
                    case "MINING_BARRAGE" -> miningBarrageDefault = lastInt;
                    case "DISABLE_COMBAT_ELYTRA" -> disableCombatElytraDefault = lastInt;
                    default -> {}
                }
            }
        }
        assertEquals(Integer.valueOf(1), originSandboxDefault, "ORIGIN_SANDBOX_MODE bytecode default must be true");
        assertEquals(Integer.valueOf(9), originMaxUltsDefault, "ORIGIN_MAX_ULTIMATES bytecode default must be 9");
        assertEquals(Integer.valueOf(1), miningBarrageDefault, "MINING_BARRAGE bytecode default must be true");
        assertEquals(Integer.valueOf(0), disableCombatElytraDefault, "DISABLE_COMBAT_ELYTRA bytecode default must be false");

        for (String langPath : List.of("assets/jcraft/lang/en_us.json", "assets/jcraft/lang/pt_br.json")) {
            JsonObject langObj = JsonParser.parseString(
                    Files.readString(RESOURCES_ROOT.resolve(langPath), StandardCharsets.UTF_8)).getAsJsonObject();
            assertTrue(langObj.has("jcraft.config.preset.solo")
                            && langObj.has("jcraft.serverconfig.option.origin_sandbox_mode")
                            && langObj.has("jcraft.origin.preset.world_sovereign")
                            && langObj.has("jcraft.radial.origin_flight_on")
                            && langObj.has("jcraft.radial.origin_safe_base_on")
                            && langObj.has("jcraft.origin.arsenal.flight_on")
                            && langObj.has("jcraft.origin.arsenal.safe_base_on"),
                    langPath + " must contain Origin Singleplayer Sovereign & Radial/Arsenal toggle keys");
        }
    }
}
