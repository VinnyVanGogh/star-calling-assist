package com.starcallingassist.modules.neareststar;

import com.starcallingassist.objects.Star;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.runelite.client.ui.overlay.OverlayPanel;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.components.LayoutableRenderableEntity;

/**
 * Shows the nearest active star the player can mine with their current Mining level.
 */
public class NearestStarOverlay extends OverlayPanel
{
	private final BooleanSupplier enabled;
	private final Supplier<NearestStarFinder.Match> match;

	public NearestStarOverlay(BooleanSupplier enabled, Supplier<NearestStarFinder.Match> match)
	{
		super();
		this.enabled = enabled;
		this.match = match;

		setPosition(OverlayPosition.TOP_LEFT);
		setPriority(PRIORITY_LOW);
		OverlayStyle.frame(panelComponent, OverlayStyle.WIDTH);
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		if (!enabled.getAsBoolean())
		{
			return null;
		}

		NearestStarFinder.Match nearest = match.get();
		if (nearest == null)
		{
			return null;
		}

		Star star = nearest.getStar();
		String location = star.getLocation().getName();
		List<LayoutableRenderableEntity> children = panelComponent.getChildren();

		children.add(new OverlayStyle.Header("Nearest star", "T" + nearest.getTier(), OverlayStyle.GOOD));
		children.add(new OverlayStyle.Row(location == null ? "Unknown location" : location, OverlayStyle.TEXT).lines(2));
		children.add(new OverlayStyle.Rule());
		children.add(new OverlayStyle.Row("World", OverlayStyle.MUTED)
			.right(nearest.isCurrentWorld() ? star.getWorld() + " (this world)" : String.valueOf(star.getWorld()),
				nearest.isCurrentWorld() ? OverlayStyle.GOOD : OverlayStyle.TEXT));
		children.add(new OverlayStyle.Row("Distance", OverlayStyle.MUTED)
			.right(formatDistance(nearest.getDistance()), OverlayStyle.TEXT));

		if (!nearest.isCurrentWorld())
		{
			children.add(new OverlayStyle.Row("Shift-right-click to hop", OverlayStyle.MUTED));
		}

		return super.render(graphics);
	}

	static String formatDistance(int tiles)
	{
		if (tiles <= 0)
		{
			return "Here";
		}

		return tiles == 1 ? "1 tile" : String.format(Locale.ROOT, "%,d tiles", tiles);
	}
}
