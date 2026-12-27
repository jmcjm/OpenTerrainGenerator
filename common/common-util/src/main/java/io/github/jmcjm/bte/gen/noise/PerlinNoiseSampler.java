package io.github.jmcjm.bte.gen.noise;

import java.util.Random;

import io.github.jmcjm.bte.util.helpers.MathHelper;

// Derived from net.minecraft.world.gen.ImprovedNoiseGenerator
public class PerlinNoiseSampler
{
	private final double xOffset;
	final double yOffset;
	private final double zOffset;
	private final byte[] permutations;

	public PerlinNoiseSampler(Random random)
	{
		this.xOffset = random.nextDouble() * 256.0D;
		this.yOffset = random.nextDouble() * 256.0D;
		this.zOffset = random.nextDouble() * 256.0D;
		this.permutations = new byte[256];

		for (int i = 0; i < 256; ++i)
		{
			this.permutations[i] = (byte) i;
		}

		for (int k = 0; k < 256; ++k)
		{
			int j = random.nextInt(256 - k);
			byte b0 = this.permutations[k];
			this.permutations[k] = this.permutations[k + j];
			this.permutations[k + j] = b0;
		}

	}

	private static double grad(int gradIndex, double xFactor, double yFactor, double zFactor)
	{
		int i = gradIndex & 15;
		return SimplexNoiseSampler.dot(i, xFactor, yFactor, zFactor);
	}

	// TODO: yScale and yOffset params are probably wrong. More research needs to be done to figure out what these are.
	public double sample(double x, double y, double z, double yScale, double yOffset)
	{
		double d0 = x + this.xOffset;
		double d1 = y + this.yOffset;
		double d2 = z + this.zOffset;
		int i = MathHelper.floor(d0);
		int j = MathHelper.floor(d1);
		int k = MathHelper.floor(d2);
		double d3 = d0 - (double) i;
		double d4 = d1 - (double) j;
		double d5 = d2 - (double) k;
		double d6 = MathHelper.smoothstep(d3);
		double d7 = MathHelper.smoothstep(d4);
		double d8 = MathHelper.smoothstep(d5);
		double d9 = snappedOffset(yScale, yOffset, d4);

		return this.sample(i, j, k, d3, d4 - d9, d5, d6, d7, d8);
	}

	/**
	 * Adds {@code sample(x, ys[n], z, yScale, n * yScale) / divisor} to {@code out[n]} for each wanted n. The
	 * arithmetic is that of {@link #sample(double, double, double, double, double)}, operation by operation, so the
	 * results are bit for bit the same; what does not depend on y is only computed once.
	 */
	void addColumn(double x, double[] ys, double z, double yScale, double divisor, boolean[] wanted, double[] out)
	{
		double shiftedX = x + this.xOffset;
		double shiftedZ = z + this.zOffset;
		int sectionX = MathHelper.floor(shiftedX);
		int sectionZ = MathHelper.floor(shiftedZ);
		double localX = shiftedX - (double) sectionX;
		double localZ = shiftedZ - (double) sectionZ;
		double smoothedX = MathHelper.smoothstep(localX);
		double smoothedZ = MathHelper.smoothstep(localZ);
		int x0 = this.permute(sectionX);
		int x1 = this.permute(sectionX + 1);

		// The gradients of the 8 corners stay the same while y stays in one section.
		boolean hasGradients = false;
		int gradientSectionY = 0;
		int g000 = 0, g100 = 0, g010 = 0, g110 = 0, g001 = 0, g101 = 0, g011 = 0, g111 = 0;
		for (int n = 0; n < out.length; n++)
		{
			if (!wanted[n])
			{
				continue;
			}
			double shiftedY = ys[n] + this.yOffset;
			int sectionY = MathHelper.floor(shiftedY);
			double fractionY = shiftedY - (double) sectionY;
			if (!hasGradients || sectionY != gradientSectionY)
			{
				int x0y0 = this.permute(x0 + sectionY) + sectionZ;
				int x0y1 = this.permute(x0 + sectionY + 1) + sectionZ;
				int x1y0 = this.permute(x1 + sectionY) + sectionZ;
				int x1y1 = this.permute(x1 + sectionY + 1) + sectionZ;
				g000 = this.permute(x0y0);
				g100 = this.permute(x1y0);
				g010 = this.permute(x0y1);
				g110 = this.permute(x1y1);
				g001 = this.permute(x0y0 + 1);
				g101 = this.permute(x1y0 + 1);
				g011 = this.permute(x0y1 + 1);
				g111 = this.permute(x1y1 + 1);
				gradientSectionY = sectionY;
				hasGradients = true;
			}
			double localY = fractionY - snappedOffset(yScale, (double) n * yScale, fractionY);
			out[n] += MathHelper.lerp3(smoothedX, MathHelper.smoothstep(fractionY), smoothedZ,
				grad(g000, localX, localY, localZ),
				grad(g100, localX - 1.0D, localY, localZ),
				grad(g010, localX, localY - 1.0D, localZ),
				grad(g110, localX - 1.0D, localY - 1.0D, localZ),
				grad(g001, localX, localY, localZ - 1.0D),
				grad(g101, localX - 1.0D, localY, localZ - 1.0D),
				grad(g011, localX, localY - 1.0D, localZ - 1.0D),
				grad(g111, localX - 1.0D, localY - 1.0D, localZ - 1.0D)) / divisor;
		}
	}

	private static double snappedOffset(double yScale, double yOffset, double fractionY)
	{
		if (yScale == 0.0D)
		{
			return 0.0D;
		}
		return (double) MathHelper.floor(Math.min(yOffset, fractionY) / yScale) * yScale;
	}

	private int permute(int idx)
	{
		return this.permutations[idx & 255] & 255;
	}

	private double sample(int sectionX, int sectionY, int sectionZ, double localX, double localY, double localZ, double smoothedX, double smoothedY, double smoothedZ)
	{
		int i = this.permute(sectionX) + sectionY;
		int j = this.permute(i) + sectionZ;
		int k = this.permute(i + 1) + sectionZ;
		int l = this.permute(sectionX + 1) + sectionY;
		int i1 = this.permute(l) + sectionZ;
		int j1 = this.permute(l + 1) + sectionZ;
		double d0 = grad(this.permute(j), localX, localY, localZ);
		double d1 = grad(this.permute(i1), localX - 1.0D, localY, localZ);
		double d2 = grad(this.permute(k), localX, localY - 1.0D, localZ);
		double d3 = grad(this.permute(j1), localX - 1.0D, localY - 1.0D, localZ);
		double d4 = grad(this.permute(j + 1), localX, localY, localZ - 1.0D);
		double d5 = grad(this.permute(i1 + 1), localX - 1.0D, localY, localZ - 1.0D);
		double d6 = grad(this.permute(k + 1), localX, localY - 1.0D, localZ - 1.0D);
		double d7 = grad(this.permute(j1 + 1), localX - 1.0D, localY - 1.0D, localZ - 1.0D);
		return MathHelper.lerp3(smoothedX, smoothedY, smoothedZ, d0, d1, d2, d3, d4, d5, d6, d7);
	}
}
