package de.militarymod.client;

import de.militarymod.MilitaryMod;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/**
 * Box models of the six convoy vehicles (front = -Z, the ground is at y = 24 px). All of them share one texture layout
 * (see tools/gen_vehicles.py): camouflage, dark metal, glass, light grey and tread zones lie one below the other, a box
 * takes its look from the zone its texture offset points into.
 */
public class ConvoyModel extends EntityModel<ConvoyRenderState> {
	public enum Kind {
		MISSILE_DEFENSE("missile_defense_vehicle", 2.2F),
		ANTI_AIR("anti_air_vehicle", 1.8F),
		HOWITZER("self_propelled_howitzer", 1.9F),
		TROOP_CARRIER("troop_carrier", 1.7F),
		COMMAND("command_vehicle", 2.2F),
		JEEP("recon_jeep", 1.1F),
		TANK_DESTROYER("tank_destroyer", 1.9F);

		public final String id;
		public final float shadow;

		Kind(String id, float shadow) {
			this.id = id;
			this.shadow = shadow;
		}
	}

	// vertical start of the texture zones (the texture is 256 x 256)
	private static final int CAMO = 0;
	private static final int DARK = 96;
	private static final int GLASS = 144;
	private static final int LIGHT = 160;
	private static final int TREAD = 184;

	private final @Nullable ModelPart turret;
	private final @Nullable ModelPart gun;
	private final @Nullable ModelPart dish;
	private final @Nullable ModelPart mast;
	private final float gunRestZ;
	private final float mastRestY;

	public ConvoyModel(ModelPart root, Kind kind) {
		super(root);
		ModelPart turretPart = root.hasChild("turret") ? root.getChild("turret") : null;
		this.turret = turretPart;
		this.gun = turretPart != null && turretPart.hasChild("gun") ? turretPart.getChild("gun") : null;
		this.mast = root.hasChild("mast") ? root.getChild("mast") : null;
		ModelPart dishPart = null;
		if (turretPart != null && turretPart.hasChild("dish")) {
			dishPart = turretPart.getChild("dish");
		} else if (root.hasChild("dish")) {
			dishPart = root.getChild("dish");
		} else if (this.mast != null && this.mast.hasChild("dish")) {
			dishPart = this.mast.getChild("dish");
		}
		this.dish = dishPart;
		this.gunRestZ = this.gun != null ? this.gun.z : 0.0F;
		this.mastRestY = this.mast != null ? this.mast.y : 0.0F;
	}

	public static ModelLayerLocation layer(Kind kind) {
		return new ModelLayerLocation(MilitaryMod.id("convoy_" + kind.id), "main");
	}

	private static CubeListBuilder cubes() {
		return CubeListBuilder.create();
	}

	/** One box whose texture comes from the given zone. */
	private static void box(CubeListBuilder b, int zone, float x, float y, float z, float w, float h, float d) {
		b.texOffs(0, zone).addBox(x, y, z, w, h, d);
	}

	public static LayerDefinition createLayer(Kind kind) {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		switch (kind) {
			case MISSILE_DEFENSE -> missileDefense(root);
			case ANTI_AIR -> antiAir(root);
			case HOWITZER -> howitzer(root);
			case TROOP_CARRIER -> troopCarrier(root);
			case COMMAND -> command(root);
			case JEEP -> jeep(root);
			case TANK_DESTROYER -> tankDestroyer(root);
		}
		return LayerDefinition.create(mesh, 256, 256);
	}

	// ------------------------------------------------------------------ chassis

	/** Four-axle truck with a cab at the front. */
	private static void truck(PartDefinition root) {
		CubeListBuilder wheels = cubes();
		for (int z : new int[] {-32, -18, 12, 26}) {
			box(wheels, TREAD, -17.0F, 14.0F, z - 5.0F, 4.0F, 10.0F, 10.0F);
			box(wheels, TREAD, 13.0F, 14.0F, z - 5.0F, 4.0F, 10.0F, 10.0F);
		}
		root.addOrReplaceChild("wheels", wheels, PartPose.ZERO);
		CubeListBuilder body = cubes();
		box(body, CAMO, -15.0F, 9.0F, -44.0F, 30.0F, 5.0F, 82.0F);
		box(body, CAMO, -15.0F, -8.0F, -44.0F, 30.0F, 17.0F, 16.0F);
		box(body, GLASS, -14.0F, -4.0F, -45.0F, 28.0F, 8.0F, 1.0F);
		root.addOrReplaceChild("body", body, PartPose.ZERO);
	}

	/** Tracked hull of the SAM vehicle and the self-propelled howitzer. */
	private static void tracked(PartDefinition root) {
		CubeListBuilder tracks = cubes();
		box(tracks, TREAD, -24.0F, 10.0F, -30.0F, 10.0F, 14.0F, 56.0F);
		box(tracks, TREAD, 14.0F, 10.0F, -30.0F, 10.0F, 14.0F, 56.0F);
		root.addOrReplaceChild("tracks", tracks, PartPose.ZERO);
		CubeListBuilder hull = cubes();
		box(hull, CAMO, -20.0F, 4.0F, -32.0F, 40.0F, 7.0F, 62.0F);
		box(hull, CAMO, -14.0F, -2.0F, -26.0F, 28.0F, 6.0F, 46.0F);
		box(hull, GLASS, -8.0F, -1.0F, -27.0F, 16.0F, 3.0F, 1.0F);
		root.addOrReplaceChild("hull", hull, PartPose.ZERO);
	}

	// ------------------------------------------------------------------ vehicles

	private static void missileDefense(PartDefinition root) {
		truck(root);
		CubeListBuilder deck = cubes();
		box(deck, CAMO, -14.0F, 3.0F, -24.0F, 28.0F, 6.0F, 60.0F);
		root.addOrReplaceChild("deck", deck, PartPose.ZERO);
		// the interceptor rack, hinged at the rear of the deck and raised steeply
		CubeListBuilder rack = cubes();
		box(rack, CAMO, -13.0F, -2.0F, -34.0F, 26.0F, 2.0F, 34.0F);
		for (float x : new float[] {-11.0F, -3.5F, 4.0F}) {
			for (float y : new float[] {-9.0F, -16.0F}) {
				box(rack, DARK, x, y, -40.0F, 7.0F, 7.0F, 40.0F);
			}
		}
		root.addOrReplaceChild("rack", rack, PartPose.offsetAndRotation(0.0F, 3.0F, 32.0F, -1.13F, 0.0F, 0.0F));
		addRoofRadar(root, 8.0F, -8.0F, -36.0F);
	}

	/** A small spinning radar on a mast, pivot on the roof. */
	private static void addRoofRadar(PartDefinition parent, float x, float y, float z) {
		CubeListBuilder radar = cubes();
		box(radar, DARK, -1.0F, -4.0F, -1.0F, 2.0F, 4.0F, 2.0F);
		box(radar, LIGHT, -7.0F, -6.0F, -2.0F, 14.0F, 2.0F, 4.0F);
		parent.addOrReplaceChild("dish", radar, PartPose.offset(x, y, z));
	}

	private static void antiAir(PartDefinition root) {
		tracked(root);
		PartDefinition turret = root.addOrReplaceChild("turret", cubes().texOffs(0, CAMO).addBox(-14.0F, -9.0F, -12.0F, 28.0F, 9.0F, 26.0F),
			PartPose.offset(0.0F, -2.0F, 6.0F));
		CubeListBuilder tubes = cubes();
		for (float x : new float[] {-10.0F, 3.0F}) {
			for (float y : new float[] {-5.0F, -13.0F}) {
				box(tubes, DARK, x, y, -30.0F, 7.0F, 7.0F, 34.0F);
			}
		}
		box(tubes, CAMO, -11.0F, -14.0F, 4.0F, 22.0F, 16.0F, 8.0F);
		turret.addOrReplaceChild("gun", tubes, PartPose.offset(0.0F, -6.0F, -8.0F));
		CubeListBuilder radar = cubes();
		box(radar, DARK, -1.0F, -6.0F, -1.0F, 2.0F, 6.0F, 2.0F);
		box(radar, LIGHT, -8.0F, -8.0F, -2.0F, 16.0F, 2.0F, 4.0F);
		turret.addOrReplaceChild("dish", radar, PartPose.offset(-9.0F, -9.0F, 9.0F));
	}

	private static void howitzer(PartDefinition root) {
		tracked(root);
		CubeListBuilder cab = cubes();
		box(cab, CAMO, -15.0F, -11.0F, -12.0F, 30.0F, 11.0F, 28.0F);
		box(cab, CAMO, -6.0F, -8.0F, -15.0F, 12.0F, 8.0F, 3.0F);
		box(cab, CAMO, -10.0F, -9.0F, 16.0F, 20.0F, 7.0F, 6.0F);
		PartDefinition turret = root.addOrReplaceChild("turret", cab, PartPose.offset(0.0F, -2.0F, 8.0F));
		CubeListBuilder barrel = cubes();
		box(barrel, DARK, -2.5F, -2.5F, -42.0F, 5.0F, 5.0F, 42.0F);
		box(barrel, DARK, -3.5F, -3.5F, -48.0F, 7.0F, 7.0F, 6.0F);
		box(barrel, DARK, -4.0F, -4.0F, 0.0F, 8.0F, 8.0F, 8.0F);
		turret.addOrReplaceChild("gun", barrel, PartPose.offset(0.0F, -6.0F, -12.0F));
	}

	private static void troopCarrier(PartDefinition root) {
		CubeListBuilder wheels = cubes();
		for (int z : new int[] {-34, -12, 12, 34}) {
			box(wheels, TREAD, -19.0F, 14.0F, z - 5.0F, 4.0F, 10.0F, 10.0F);
			box(wheels, TREAD, 15.0F, 14.0F, z - 5.0F, 4.0F, 10.0F, 10.0F);
		}
		root.addOrReplaceChild("wheels", wheels, PartPose.ZERO);
		CubeListBuilder hull = cubes();
		box(hull, CAMO, -17.0F, 2.0F, -42.0F, 34.0F, 12.0F, 84.0F);
		box(hull, CAMO, -15.0F, -7.0F, -24.0F, 30.0F, 9.0F, 56.0F);
		box(hull, CAMO, -15.0F, -3.0F, -40.0F, 30.0F, 5.0F, 16.0F);
		box(hull, GLASS, -12.0F, -6.0F, -26.0F, 24.0F, 4.0F, 1.0F);
		root.addOrReplaceChild("hull", hull, PartPose.ZERO);
		PartDefinition turret = root.addOrReplaceChild("turret", cubes().texOffs(0, CAMO).addBox(-6.0F, -4.0F, -6.0F, 12.0F, 4.0F, 12.0F)
			.texOffs(0, DARK).addBox(-8.0F, -10.0F, -8.0F, 16.0F, 8.0F, 2.0F), PartPose.offset(0.0F, -7.0F, -6.0F));
		CubeListBuilder mg = cubes();
		box(mg, DARK, -1.5F, -1.5F, -24.0F, 3.0F, 3.0F, 24.0F);
		box(mg, DARK, -3.0F, -3.0F, -2.0F, 6.0F, 6.0F, 8.0F);
		turret.addOrReplaceChild("gun", mg, PartPose.offset(0.0F, -5.0F, -3.0F));
	}

	private static void command(PartDefinition root) {
		truck(root);
		CubeListBuilder shelter = cubes();
		box(shelter, CAMO, -15.0F, -10.0F, -26.0F, 30.0F, 19.0F, 56.0F);
		box(shelter, LIGHT, -8.0F, -14.0F, -10.0F, 16.0F, 4.0F, 16.0F);
		box(shelter, DARK, 11.0F, -22.0F, -40.0F, 1.0F, 14.0F, 1.0F);
		root.addOrReplaceChild("shelter", shelter, PartPose.ZERO);
		// folding mast with the big dish on top
		PartDefinition mast = root.addOrReplaceChild("mast", cubes().texOffs(0, DARK).addBox(-2.0F, -26.0F, -2.0F, 4.0F, 26.0F, 4.0F),
			PartPose.offset(0.0F, -10.0F, 14.0F));
		CubeListBuilder dish = cubes();
		box(dish, LIGHT, -14.0F, -3.0F, -5.0F, 28.0F, 3.0F, 10.0F);
		box(dish, DARK, -1.0F, -9.0F, -1.0F, 2.0F, 6.0F, 2.0F);
		mast.addOrReplaceChild("dish", dish, PartPose.offset(0.0F, -26.0F, 0.0F));
	}

	private static void jeep(PartDefinition root) {
		CubeListBuilder wheels = cubes();
		for (int z : new int[] {-16, 18}) {
			box(wheels, TREAD, -16.0F, 16.0F, z - 4.0F, 4.0F, 8.0F, 8.0F);
			box(wheels, TREAD, 12.0F, 16.0F, z - 4.0F, 4.0F, 8.0F, 8.0F);
		}
		root.addOrReplaceChild("wheels", wheels, PartPose.ZERO);
		CubeListBuilder body = cubes();
		box(body, CAMO, -13.0F, 9.0F, -28.0F, 26.0F, 7.0F, 56.0F);
		box(body, CAMO, -11.0F, 4.0F, -28.0F, 22.0F, 5.0F, 22.0F);
		box(body, CAMO, -11.0F, 3.0F, 2.0F, 22.0F, 6.0F, 3.0F);
		box(body, CAMO, -12.0F, 3.0F, 10.0F, 24.0F, 6.0F, 18.0F);
		box(body, GLASS, -10.0F, -4.0F, -7.0F, 20.0F, 8.0F, 1.0F);
		box(body, DARK, -12.0F, -8.0F, -2.0F, 2.0F, 12.0F, 2.0F);
		box(body, DARK, 10.0F, -8.0F, -2.0F, 2.0F, 12.0F, 2.0F);
		box(body, DARK, -12.0F, -10.0F, -2.0F, 24.0F, 2.0F, 2.0F);
		root.addOrReplaceChild("body", body, PartPose.ZERO);
		PartDefinition turret = root.addOrReplaceChild("turret", cubes().texOffs(0, DARK).addBox(-1.5F, -10.0F, -1.5F, 3.0F, 10.0F, 3.0F),
			PartPose.offset(0.0F, 3.0F, 18.0F));
		CubeListBuilder mg = cubes();
		box(mg, DARK, -1.5F, -1.5F, -18.0F, 3.0F, 3.0F, 18.0F);
		box(mg, DARK, -2.5F, -2.5F, -3.0F, 5.0F, 5.0F, 8.0F);
		box(mg, DARK, -6.0F, -6.0F, -6.0F, 12.0F, 7.0F, 1.0F);
		turret.addOrReplaceChild("gun", mg, PartPose.offset(0.0F, -10.0F, 0.0F));
	}

	/**
	 * Tank destroyer: a low casemate with a sloped front plate and a long gun in a mantlet that swings only a little
	 * ("turret" is the mantlet, "gun" the barrel).
	 */
	private static void tankDestroyer(PartDefinition root) {
		CubeListBuilder tracks = cubes();
		box(tracks, TREAD, -23.0F, 10.0F, -30.0F, 10.0F, 14.0F, 58.0F);
		box(tracks, TREAD, 13.0F, 10.0F, -30.0F, 10.0F, 14.0F, 58.0F);
		root.addOrReplaceChild("tracks", tracks, PartPose.ZERO);
		CubeListBuilder hull = cubes();
		box(hull, CAMO, -20.0F, 6.0F, -34.0F, 40.0F, 8.0F, 66.0F);
		box(hull, CAMO, -16.0F, -4.0F, -22.0F, 32.0F, 10.0F, 46.0F);
		box(hull, CAMO, -16.0F, -1.0F, 24.0F, 32.0F, 7.0F, 8.0F);
		// the wedge under the sloped front plate
		box(hull, CAMO, -17.0F, 0.0F, -26.0F, 34.0F, 6.0F, 4.0F);
		box(hull, CAMO, -17.0F, 3.5F, -30.0F, 34.0F, 2.5F, 4.0F);
		// fenders over the tracks
		box(hull, CAMO, -24.0F, 8.0F, -31.0F, 12.0F, 2.0F, 60.0F);
		box(hull, CAMO, 12.0F, 8.0F, -31.0F, 12.0F, 2.0F, 60.0F);
		// hatches, commander's cupola with its periscope, engine grille
		box(hull, DARK, 3.0F, -6.0F, -10.0F, 8.0F, 2.0F, 8.0F);
		box(hull, DARK, -9.0F, -7.0F, 8.0F, 8.0F, 3.0F, 8.0F);
		box(hull, GLASS, -8.0F, -8.0F, 9.0F, 6.0F, 1.0F, 6.0F);
		box(hull, DARK, -10.0F, -2.0F, 26.0F, 20.0F, 1.0F, 5.0F);
		root.addOrReplaceChild("hull", hull, PartPose.ZERO);
		// glacis: a thin plate from the lower nose up to the front of the casemate roof
		root.addOrReplaceChild("glacis", cubes().texOffs(0, CAMO).addBox(-18.0F, 0.0F, 0.0F, 36.0F, 3.0F, 15.6F),
			PartPose.offsetAndRotation(0.0F, 6.0F, -34.0F, 0.695F, 0.0F, 0.0F));
		PartDefinition mantlet = root.addOrReplaceChild("turret", cubes().texOffs(0, CAMO).addBox(-7.0F, -4.0F, -6.0F, 14.0F, 8.0F, 8.0F),
			PartPose.offset(0.0F, 0.0F, -24.0F));
		CubeListBuilder barrel = cubes();
		box(barrel, DARK, -2.5F, -2.5F, -42.0F, 5.0F, 5.0F, 42.0F);
		box(barrel, DARK, -3.5F, -3.5F, -48.0F, 7.0F, 7.0F, 6.0F);
		box(barrel, DARK, -3.5F, -3.5F, -22.0F, 7.0F, 7.0F, 8.0F);
		mantlet.addOrReplaceChild("gun", barrel, PartPose.offset(0.0F, 0.0F, -6.0F));
	}

	@Override
	public void setupAnim(ConvoyRenderState state) {
		super.setupAnim(state);
		if (turret != null) {
			turret.yRot = state.turretYaw * Mth.DEG_TO_RAD;
		}
		if (gun != null) {
			gun.xRot = -state.gunPitch * Mth.DEG_TO_RAD;
			gun.z = gunRestZ + state.recoil * 6.0F;
		}
		if (dish != null) {
			dish.yRot = state.dishSpin;
		}
		if (mast != null) {
			mast.y = mastRestY + (1.0F - state.mast) * 22.0F;
		}
	}
}
