package com.starcallingassist.modules.neareststar;

import com.starcallingassist.enums.StarLocationDetails;
import com.starcallingassist.objects.Star;
import java.util.List;
import javax.annotation.Nullable;
import lombok.AllArgsConstructor;
import lombok.Getter;
import net.runelite.api.coords.WorldPoint;

/**
 * Picks the nearest star the player can mine out of a list of active stars.
 */
public class NearestStarFinder
{
	/**
	 * Mining levels needed per star tier. A size N star needs level 10 * N to mine.
	 *
	 * @see <a href="https://oldschool.runescape.wiki/w/Shooting_Stars#Mining">Shooting Stars - Mining</a>
	 */
	private static final int LEVELS_PER_TIER = 10;

	@AllArgsConstructor
	public static class Candidate
	{
		@Getter
		private final Star star;

		/**
		 * The tier to judge the star by. This is the estimated tier when the player has "Use estimated tiers" on.
		 */
		@Getter
		private final int tier;
	}

	@AllArgsConstructor
	public static class Match
	{
		@Getter
		private final Star star;

		@Getter
		private final int tier;

		/**
		 * Distance in tiles from the player to the star, ignoring the plane.
		 */
		@Getter
		private final int distance;

		@Getter
		private final boolean currentWorld;
	}

	private NearestStarFinder()
	{
	}

	/**
	 * Whether a star of the given tier can be mined with the given Mining level.
	 */
	public static boolean canMine(int tier, int miningLevel)
	{
		return tier >= 1 && miningLevel >= tier * LEVELS_PER_TIER;
	}

	/**
	 * Find the nearest star the player can mine. Stars at the same distance are ordered by being on the current world
	 * first (no hop needed), then by the highest tier, then by the lowest world number.
	 *
	 * @param candidates   The stars to choose from.
	 * @param player       Where the player is standing.
	 * @param miningLevel  The player's (boosted) Mining level.
	 * @param currentWorld The world the player is on.
	 * @return The nearest mineable star, or null if there is none.
	 */
	@Nullable
	public static Match find(List<Candidate> candidates, @Nullable WorldPoint player, int miningLevel, int currentWorld)
	{
		if (player == null)
		{
			return null;
		}

		Match best = null;

		for (Candidate candidate : candidates)
		{
			Star star = candidate.getStar();
			if (star == null || star.getWorld() == null || star.getLocation() == null)
			{
				continue;
			}

			if (!canMine(candidate.getTier(), miningLevel))
			{
				continue;
			}

			StarLocationDetails details = star.getLocation().getStarLocationDetails();
			if (details == null)
			{
				continue;
			}

			Match match = new Match(
				star,
				candidate.getTier(),
				details.getWorldArea().distanceTo2D(player),
				star.getWorld() == currentWorld
			);

			if (best == null || isBetter(match, best))
			{
				best = match;
			}
		}

		return best;
	}

	private static boolean isBetter(Match match, Match best)
	{
		if (match.getDistance() != best.getDistance())
		{
			return match.getDistance() < best.getDistance();
		}

		if (match.isCurrentWorld() != best.isCurrentWorld())
		{
			return match.isCurrentWorld();
		}

		if (match.getTier() != best.getTier())
		{
			return match.getTier() > best.getTier();
		}

		return match.getStar().getWorld() < best.getStar().getWorld();
	}
}
