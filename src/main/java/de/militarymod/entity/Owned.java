package de.militarymod.entity;

import de.militarymod.team.Team;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Something with an owner and a team: warships, submarines, mines and torpedoes. Used for friend or foe at sea (see {@link Sonar}). */
public interface Owned {
	@Nullable UUID owner();

	@Nullable Team team();
}
