package io.github.jmcjm.bte.util.materials;

import io.github.jmcjm.bte.util.BTEDirection;

public class MaterialProperties
{
	public static final MaterialProperty<Integer> AGE_0_25 = new MaterialProperty<>("age");
	public static final MaterialProperty<Integer> AGE_0_3 = new MaterialProperty<>("age");
	public static final MaterialProperty<Integer> PICKLES_1_4 = new MaterialProperty<>("pickles");
	public static final MaterialProperty<Integer> SNOW_LAYERS = new MaterialProperty<>("layers");

	public static final MaterialProperty<Boolean> SNOWY = new MaterialProperty<>("snowy");

	public static final MaterialProperty<BTEDirection> HORIZONTAL_DIRECTION = new MaterialProperty<>("horizontal_direction");
}
