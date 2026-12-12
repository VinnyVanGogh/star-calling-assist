package com.starcallingassist.modules.neareststar;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.starcallingassist.enums.StarLocationDetails;
import com.starcallingassist.objects.Star;
import com.starcallingassist.objects.StarLocation;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import org.junit.Test;

public class NearestStarOverlayTest
{
	private static final StarLocationDetails LOCATION = StarLocationDetails.values()[0];

	private static final NearestStarFinder.Match MATCH = new NearestStarFinder.Match(
		new Star(302, new StarLocation(LOCATION.getName()), 7, ""), 7, 1234, false);

	@Test
	public void drawsNothingWhenTheConfigIsOff()
	{
		NearestStarOverlay overlay = new NearestStarOverlay(() -> false, () -> MATCH);

		assertNull(render(overlay));
	}

	@Test
	public void drawsNothingWhenNoStarCanBeMined()
	{
		NearestStarOverlay overlay = new NearestStarOverlay(() -> true, () -> null);

		assertNull(render(overlay));
	}

	@Test
	public void drawsTheCardForAMatch()
	{
		NearestStarOverlay overlay = new NearestStarOverlay(() -> true, () -> MATCH);

		Dimension size = render(overlay);

		assertNotNull(size);
		assertTrue(size.width > 0);
	}

	@Test
	public void formatsDistance()
	{
		assertEquals("Here", NearestStarOverlay.formatDistance(0));
		assertEquals("1 tile", NearestStarOverlay.formatDistance(1));
		assertEquals("1,234 tiles", NearestStarOverlay.formatDistance(1234));
	}

	private static Dimension render(NearestStarOverlay overlay)
	{
		BufferedImage image = new BufferedImage(400, 300, BufferedImage.TYPE_INT_ARGB);
		Graphics2D graphics = image.createGraphics();
		try
		{
			return overlay.render(graphics);
		}
		finally
		{
			graphics.dispose();
		}
	}
}
