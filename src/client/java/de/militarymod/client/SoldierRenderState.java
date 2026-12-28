package de.militarymod.client;

import de.militarymod.entity.SoldierEntity;
import de.militarymod.team.Team;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;

public class SoldierRenderState extends HumanoidRenderState {
	public Team team = Team.RED;
	public SoldierEntity.Role role = SoldierEntity.Role.RIFLEMAN;
	public boolean aiming;
	/** Set by the renderer of the general. */
	public boolean general;
}
