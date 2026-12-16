package com.blazemod.feature;

import com.blazemod.BlazeMod;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.entity.BannerPattern;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.minecraft.world.level.block.entity.BannerPatterns;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class FlagManager {
	private FlagManager() {}

	public static Path getFlagsDir() {
		return FabricLoader.getInstance().getConfigDir().resolve("blazemod").resolve("flags");
	}

	public static void init() {
		Path dir = getFlagsDir();
		try {
			Files.createDirectories(dir);
			File[] existing = dir.toFile().listFiles((d, name) -> name.toLowerCase().endsWith(".png"));
			if (existing == null || existing.length == 0) {
				createSampleFlag(dir.resolve("sample_tricolor.png").toFile());
			}
		} catch (IOException e) {
			BlazeMod.LOGGER.error("Failed to initialize flags directory", e);
		}
	}

	private static void createSampleFlag(File file) throws IOException {
		BufferedImage img = new BufferedImage(64, 96, BufferedImage.TYPE_INT_ARGB);
		for (int y = 0; y < 96; y++) {
			int rgb = y < 32 ? Color.RED.getRGB() : (y < 64 ? Color.BLUE.getRGB() : Color.WHITE.getRGB());
			for (int x = 0; x < 64; x++) {
				img.setRGB(x, y, rgb);
			}
		}
		ImageIO.write(img, "PNG", file);
	}

	public static List<File> listFlagFiles() {
		File dir = getFlagsDir().toFile();
		File[] files = dir.listFiles((d, name) -> name.toLowerCase().endsWith(".png"));
		List<File> result = new ArrayList<>();
		if (files != null) {
			for (File f : files) {
				if (f.isFile()) result.add(f);
			}
		}
		return result;
	}

	public static boolean applyPngToBanner(MinecraftServer server, ItemStack bannerStack, File pngFile) {
		try {
			BufferedImage img = ImageIO.read(pngFile);
			if (img == null) return false;

			Registry<BannerPattern> patternReg = server.registryAccess().lookupOrThrow(Registries.BANNER_PATTERN);

			// Sample top, middle, bottom, left, right, and center colors from the PNG
			DyeColor topColor = nearestDye(sampleRegion(img, 0.0, 0.0, 1.0, 0.33));
			DyeColor midColor = nearestDye(sampleRegion(img, 0.0, 0.33, 1.0, 0.66));
			DyeColor botColor = nearestDye(sampleRegion(img, 0.0, 0.66, 1.0, 1.0));
			DyeColor leftColor = nearestDye(sampleRegion(img, 0.0, 0.0, 0.35, 1.0));
			DyeColor rightColor = nearestDye(sampleRegion(img, 0.65, 0.0, 1.0, 1.0));
			DyeColor centerColor = nearestDye(sampleRegion(img, 0.3, 0.3, 0.7, 0.7));

			BannerPatternLayers.Builder builder = new BannerPatternLayers.Builder();
			addLayer(builder, patternReg, BannerPatterns.BASE, midColor);

			if (topColor != midColor) {
				addLayer(builder, patternReg, BannerPatterns.STRIPE_TOP, topColor);
			}
			if (botColor != midColor) {
				addLayer(builder, patternReg, BannerPatterns.STRIPE_BOTTOM, botColor);
			}
			if (leftColor != midColor && leftColor != topColor) {
				addLayer(builder, patternReg, BannerPatterns.STRIPE_LEFT, leftColor);
			}
			if (rightColor != midColor && rightColor != topColor) {
				addLayer(builder, patternReg, BannerPatterns.STRIPE_RIGHT, rightColor);
			}
			if (centerColor != midColor) {
				addLayer(builder, patternReg, BannerPatterns.CIRCLE_MIDDLE, centerColor);
			}

			bannerStack.set(DataComponents.BANNER_PATTERNS, builder.build());
			CompoundTag tag = new CompoundTag();
			tag.putString("custom_flag", pngFile.getName());
			bannerStack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
			bannerStack.set(DataComponents.CUSTOM_NAME,
					Component.literal("Flag: " + pngFile.getName().replace(".png", "")));
			return true;
		} catch (IOException e) {
			BlazeMod.LOGGER.error("Failed to read PNG flag: {}", pngFile.getName(), e);
			return false;
		}
	}

	private static void addLayer(BannerPatternLayers.Builder builder, Registry<BannerPattern> reg,
			ResourceKey<BannerPattern> key, DyeColor color) {
		Optional<Holder.Reference<BannerPattern>> holder = reg.get(key);
		holder.ifPresent(h -> builder.add(h, color));
	}

	private static int[] sampleRegion(BufferedImage img, double x0, double y0, double x1, double y1) {
		int w = img.getWidth();
		int h = img.getHeight();
		int sx = Math.max(0, (int) (x0 * w));
		int sy = Math.max(0, (int) (y0 * h));
		int ex = Math.min(w, (int) (x1 * w));
		int ey = Math.min(h, (int) (y1 * h));

		long r = 0, g = 0, b = 0, count = 0;
		for (int y = sy; y < ey; y++) {
			for (int x = sx; x < ex; x++) {
				int argb = img.getRGB(x, y);
				if (((argb >> 24) & 0xFF) < 64) continue;
				r += (argb >> 16) & 0xFF;
				g += (argb >> 8) & 0xFF;
				b += argb & 0xFF;
				count++;
			}
		}
		if (count == 0) return new int[]{255, 255, 255};
		return new int[]{(int) (r / count), (int) (g / count), (int) (b / count)};
	}

	private static DyeColor nearestDye(int[] rgb) {
		DyeColor best = DyeColor.WHITE;
		double bestDist = Double.MAX_VALUE;
		for (DyeColor dye : DyeColor.values()) {
			int color = dye.getTextureDiffuseColor();
			int dr = rgb[0] - ((color >> 16) & 0xFF);
			int dg = rgb[1] - ((color >> 8) & 0xFF);
			int db = rgb[2] - (color & 0xFF);
			double dist = dr * dr + dg * dg + db * db;
			if (dist < bestDist) {
				bestDist = dist;
				best = dye;
			}
		}
		return best;
	}
}
