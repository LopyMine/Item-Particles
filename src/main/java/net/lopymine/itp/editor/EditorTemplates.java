package net.lopymine.itp.editor;

import com.mojang.datafixers.util.Either;
import java.util.*;
import net.lopymine.itp.ItemParticles;
import net.lopymine.itp.config.misc.CachedItem;
import net.lopymine.itp.config.particle.*;
import net.lopymine.itp.config.range.IntegerRange;
import net.lopymine.itp.element.color.StandardColorProvider;
import net.lopymine.itp.element.spawner.ParticleSpawnAreaId;
import net.lopymine.itp.element.predicate.nbt.NbtNodeMatch;
import net.lopymine.itp.element.size.*;
import net.lopymine.itp.family.*;
import net.lopymine.mossylib.utils.CodecUtils;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.*;

public class EditorTemplates {

	public static FamilyParticleConfig createTemplateFamily() {
		int priority = 1000;
		ArrayList<FamilyParticle> particles = new ArrayList<>();
		try {
			FamilyParticleConfig fallback = FamilyParticlesConfigManager.getInstance().getFallbackConfig();
			particles.addAll(EditorFamiliesIndex.deepCopy(fallback, null).getParticles());
		} catch (IllegalArgumentException ignored) {
			particles.add(FamilyParticle.create());
		}
		return new FamilyParticleConfig(priority, new ItemFilters(), particles);
	}

	public static ParticleConfig createTemplateConfig() {
		return createTemplateConfig(getTemplateItem());
	}

	public static ParticleConfig createTemplateConfig(Item item) {
		ParticleConfig config = EditorConfigsIndex.deepCopy(CodecUtils.parseNewInstanceHacky(ParticleConfig.CODEC));
		config.setLifeTimeTicks(20);
		config.setSize(DynamicSizesWithInterpolation.fromStatic(new StaticSize(8.0D, 8.0D)));
		config.setHolders(new HashSet<>(Set.of(createTemplateHolder(item))));
		return config;
	}

	public static ParticleHolder createTemplateHolder(Item item) {
		return new ParticleHolder(
				"CreatedParticle@" + new Random().nextInt(100000),
				Either.left(new CachedItem(item)),
				NbtNodeMatch.ANY,
				new HashSet<>(),
				ParticleSpawnAreaId.full(),
				new IntegerRange(1, 3),
				new IntegerRange(10, 20),
				new StandardColorProvider(),
				0.1D
		);
	}

	public static Item getTemplateItem() {
		Identifier templateItemId = ItemParticles.id("minecraft", "diamond_sword");
		return BuiltInRegistries.ITEM.getOptional(templateItemId).orElse(Items.STONE);
	}
}
