package com.starcallingassist.modules.neareststar;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.starcallingassist.enums.StarLocationDetails;
import com.starcallingassist.objects.Star;
import com.starcallingassist.objects.StarLocation;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.Test;

public class NearestStarFinderTest
{
	private static final StarLocationDetails NEAR = StarLocationDetails.values()[0];
	private static final StarLocationDetails FAR = farthestFrom(NEAR);

	/**
	 * Mining level needed per star size, from the "Mining" table on https://oldschool.runescape.wiki/w/Shooting_Stars
	 * (size 1 = 10, size 2 = 20 ... size 9 = 90).
	 */
	@Test
	public void eachTierNeedsTenMiningLevelsPerSize()
	{
		for (int tier = 1; tier <= 9; tier++)
		{
			assertFalse("tier " + tier, NearestStarFinder.canMine(tier, tier * 10 - 1));
			assertTrue("tier " + tier, NearestStarFinder.canMine(tier, tier * 10));
		}

		assertTrue(NearestStarFinder.canMine(9, 99));
		assertFalse(NearestStarFinder.canMine(1, 1));
		assertFalse(NearestStarFinder.canMine(0, 99));
	}

	@Test
	public void picksTheNearestStarThePlayerCanMine()
	{
		List<NearestStarFinder.Candidate> candidates = Arrays.asList(
			candidate(301, FAR, 6),
			candidate(302, NEAR, 6)
		);

		NearestStarFinder.Match match = NearestStarFinder.find(candidates, NEAR.getWorldPoint(), 60, 500);

		assertEquals(Integer.valueOf(302), match.getStar().getWorld());
		assertEquals(0, match.getDistance());
		assertEquals(6, match.getTier());
	}

	@Test
	public void skipsANearerStarTooHighToMine()
	{
		List<NearestStarFinder.Candidate> candidates = Arrays.asList(
			candidate(301, FAR, 6),
			candidate(302, NEAR, 7)
		);

		NearestStarFinder.Match match = NearestStarFinder.find(candidates, NEAR.getWorldPoint(), 69, 500);

		assertEquals(Integer.valueOf(301), match.getStar().getWorld());
	}

	@Test
	public void returnsNothingWhenNoStarCanBeMined()
	{
		List<NearestStarFinder.Candidate> candidates = Arrays.asList(
			candidate(301, FAR, 9),
			candidate(302, NEAR, 8)
		);

		assertNull(NearestStarFinder.find(candidates, NEAR.getWorldPoint(), 79, 500));
		assertNull(NearestStarFinder.find(Collections.emptyList(), NEAR.getWorldPoint(), 99, 500));
	}

	@Test
	public void returnsNothingWithoutAPlayerLocation()
	{
		assertNull(NearestStarFinder.find(Collections.singletonList(candidate(301, NEAR, 1)), null, 99, 500));
	}

	@Test
	public void skipsStarsWithoutAKnownLocation()
	{
		List<NearestStarFinder.Candidate> candidates = Arrays.asList(
			new NearestStarFinder.Candidate(new Star(301, new StarLocation("Somewhere a player typed"), 1, ""), 1),
			candidate(302, FAR, 1)
		);

		NearestStarFinder.Match match = NearestStarFinder.find(candidates, NEAR.getWorldPoint(), 99, 500);

		assertEquals(Integer.valueOf(302), match.getStar().getWorld());
	}

	@Test
	public void distanceTiePrefersTheCurrentWorld()
	{
		List<NearestStarFinder.Candidate> candidates = Arrays.asList(
			candidate(301, NEAR, 9),
			candidate(420, NEAR, 6)
		);

		NearestStarFinder.Match match = NearestStarFinder.find(candidates, NEAR.getWorldPoint(), 99, 420);

		assertEquals(Integer.valueOf(420), match.getStar().getWorld());
		assertTrue(match.isCurrentWorld());
	}

	@Test
	public void distanceTieThenPrefersTheHigherTier()
	{
		List<NearestStarFinder.Candidate> candidates = Arrays.asList(
			candidate(301, NEAR, 6),
			candidate(302, NEAR, 8)
		);

		NearestStarFinder.Match match = NearestStarFinder.find(candidates, NEAR.getWorldPoint(), 99, 500);

		assertEquals(Integer.valueOf(302), match.getStar().getWorld());
		assertFalse(match.isCurrentWorld());
	}

	@Test
	public void distanceAndTierTieThenPrefersTheLowerWorld()
	{
		List<NearestStarFinder.Candidate> candidates = Arrays.asList(
			candidate(330, NEAR, 7),
			candidate(302, NEAR, 7)
		);

		NearestStarFinder.Match match = NearestStarFinder.find(candidates, NEAR.getWorldPoint(), 99, 500);

		assertEquals(Integer.valueOf(302), match.getStar().getWorld());
	}

	@Test
	public void usesTheTierItIsGivenNotTheCalledTier()
	{
		// The module passes the estimated tier when "Use estimated tiers" is on; a called T8 that has worn down to T5
		// is mineable at 50.
		Star star = new Star(301, new StarLocation(NEAR.getName()), 8, "");
		NearestStarFinder.Match match = NearestStarFinder.find(
			Collections.singletonList(new NearestStarFinder.Candidate(star, 5)), NEAR.getWorldPoint(), 50, 500);

		assertEquals(5, match.getTier());
	}

	private static NearestStarFinder.Candidate candidate(int world, StarLocationDetails location, int tier)
	{
		return new NearestStarFinder.Candidate(new Star(world, new StarLocation(location.getName()), tier, ""), tier);
	}

	private static StarLocationDetails farthestFrom(StarLocationDetails origin)
	{
		StarLocationDetails farthest = origin;
		int distance = -1;
		for (StarLocationDetails details : StarLocationDetails.values())
		{
			int d = details.getWorldArea().distanceTo2D(origin.getWorldPoint());
			if (d > distance)
			{
				distance = d;
				farthest = details;
			}
		}
		return farthest;
	}
}
