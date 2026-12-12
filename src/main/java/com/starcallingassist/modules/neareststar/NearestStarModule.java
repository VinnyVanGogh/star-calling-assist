package com.starcallingassist.modules.neareststar;

import com.google.inject.Inject;
import com.starcallingassist.PluginModuleContract;
import com.starcallingassist.StarCallingAssistConfig;
import com.starcallingassist.enums.ChatLogLevel;
import com.starcallingassist.enums.Region;
import com.starcallingassist.enums.StarLocationDetails;
import com.starcallingassist.events.AnnouncementsRefreshed;
import com.starcallingassist.events.LogMessage;
import com.starcallingassist.events.RouteViaShortestPathRequested;
import com.starcallingassist.events.ShowStarOnWorldMapRequested;
import com.starcallingassist.events.WorldHopRequest;
import com.starcallingassist.modules.crowdsourcing.objects.AnnouncedStar;
import com.starcallingassist.modules.sidepanel.decorators.StarListGroupEntryDecorator;
import com.starcallingassist.modules.sidepanel.enums.TotalLevelType;
import com.starcallingassist.modules.sidepanel.objects.StarListEntryAttributes;
import com.starcallingassist.modules.worldutil.WorldUtilModule;
import com.starcallingassist.objects.Star;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.MenuAction;
import net.runelite.api.Player;
import net.runelite.api.Skill;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginManager;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.http.api.worlds.World;

/**
 * Module keeping track of the nearest active star the player can mine, and showing it in an overlay.
 * Stars are filtered the same way as in the side-panel, so the overlay never points at a star the player hid there.
 */
public class NearestStarModule extends PluginModuleContract
{
	private static final String MENU_TARGET = "Nearest star";

	@Inject
	private StarCallingAssistConfig config;

	@Inject
	private ConfigManager configManager;

	@Inject
	private PluginManager pluginManager;

	@Inject
	private OverlayManager overlayManager;

	@Inject
	private Client client;

	private NearestStarOverlay overlay;

	private final SidePanelFilters filters = new SidePanelFilters();

	private volatile List<AnnouncedStar> announcements = Collections.emptyList();

	private volatile NearestStarFinder.Match nearest = null;

	private String menuEntriesKey = null;

	@Override
	public void startUp()
	{
		overlay = new NearestStarOverlay(() -> config.nearestStarOverlay(), () -> nearest);
		overlayManager.add(overlay);
	}

	@Override
	public void shutDown()
	{
		overlayManager.remove(overlay);
		overlay = null;
		announcements = Collections.emptyList();
		nearest = null;
		menuEntriesKey = null;
	}

	@Subscribe
	public void onAnnouncementsRefreshed(AnnouncementsRefreshed event)
	{
		announcements = new ArrayList<>(event.getAnnouncements());
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		if (event.getGameState() != GameState.LOGGED_IN)
		{
			nearest = null;
		}
	}

	@Subscribe
	public void onGameTick(GameTick tick)
	{
		nearest = config.nearestStarOverlay() ? findNearestStar() : null;
		updateMenuEntries(nearest);
	}

	private NearestStarFinder.Match findNearestStar()
	{
		Player player = client.getLocalPlayer();
		if (player == null)
		{
			return null;
		}

		filters.refreshVisibleRegions();

		List<NearestStarFinder.Candidate> candidates = new ArrayList<>();
		for (AnnouncedStar announcement : announcements)
		{
			Star star = announcement.getStar();
			if (star == null || star.getWorld() == null || star.getTier() == null || star.getTier() < 1 || star.getTier() > 9)
			{
				continue;
			}

			World world = WorldUtilModule.getWorldFromId(star.getWorld());
			if (world == null)
			{
				continue;
			}

			StarListEntryAttributes attributes = new StarListEntryAttributes(star, world, announcement.getUpdatedAt(), filters);
			if (!attributes.shouldBeVisible())
			{
				continue;
			}

			candidates.add(new NearestStarFinder.Candidate(star, attributes.getTier()));
		}

		return NearestStarFinder.find(
			candidates,
			WorldPoint.fromLocalInstance(client, player.getLocalLocation()),
			client.getBoostedSkillLevel(Skill.MINING),
			client.getWorld()
		);
	}

	/**
	 * Keeps the overlay's Shift-right-click options in line with the star it shows.
	 */
	private void updateMenuEntries(NearestStarFinder.Match match)
	{
		if (overlay == null)
		{
			return;
		}

		boolean canRoute = match != null && isShortestPathPluginAvailable();
		String key = match == null
			? null
			: match.getStar().getWorld() + ":" + match.getStar().getLocation().getName() + ":" + match.isCurrentWorld() + ":" + canRoute;

		if (key == null ? menuEntriesKey == null : key.equals(menuEntriesKey))
		{
			return;
		}

		menuEntriesKey = key;
		overlay.getMenuEntries().clear();

		if (match == null)
		{
			return;
		}

		final Star star = match.getStar();

		if (!match.isCurrentWorld())
		{
			overlay.addMenuEntry(MenuAction.RUNELITE_OVERLAY, "Hop to world " + star.getWorld(), MENU_TARGET, e -> hopTo(star));
		}

		if (canRoute)
		{
			overlay.addMenuEntry(MenuAction.RUNELITE_OVERLAY, "Show route", MENU_TARGET,
				e -> dispatch(new RouteViaShortestPathRequested(star)));
		}
	}

	private void hopTo(Star star)
	{
		World world = WorldUtilModule.getWorldFromId(star.getWorld());
		if (world == null)
		{
			dispatch(new LogMessage("Unable to hop to world *" + star.getWorld() + "*", ChatLogLevel.NORMAL));
			return;
		}

		dispatch(new WorldHopRequest(world, star));
	}

	private boolean isShortestPathPluginAvailable()
	{
		for (Plugin plugin : pluginManager.getPlugins())
		{
			if (plugin.getName().equals("Shortest Path"))
			{
				return pluginManager.isPluginActive(plugin);
			}
		}

		return false;
	}

	/**
	 * The side-panel's star and world filters, read straight from the config.
	 */
	private class SidePanelFilters implements StarListGroupEntryDecorator
	{
		private List<Region> visibleRegions = Collections.emptyList();

		/**
		 * Reads the region filters once per tick instead of once per star.
		 */
		void refreshVisibleRegions()
		{
			visibleRegions = Arrays.stream(Region.values())
				.filter(region -> Boolean.parseBoolean(
					configManager.getConfiguration(StarCallingAssistConfig.CONFIG_GROUP, region.keyName)))
				.collect(Collectors.toList());
		}

		@Override
		public boolean hasAuthorization()
		{
			return false;
		}

		@Override
		public boolean shouldEstimateTier()
		{
			return config.estimateTier();
		}

		@Override
		public boolean showFreeToPlayWorlds()
		{
			return config.showF2P();
		}

		@Override
		public boolean showMembersWorlds()
		{
			return config.showMembers();
		}

		@Override
		public boolean showPvPWorlds()
		{
			return config.showPvp();
		}

		@Override
		public boolean showHighRiskWorlds()
		{
			return config.showHighRisk();
		}

		@Override
		public TotalLevelType maxTotalLevel()
		{
			return config.totalLevelType();
		}

		@Override
		public int minTier()
		{
			return config.minTier();
		}

		@Override
		public int maxTier()
		{
			return config.maxTier();
		}

		@Override
		public int minDeadTime()
		{
			return config.minDeadTime();
		}

		@Override
		public List<Region> visibleRegions()
		{
			return visibleRegions;
		}

		@Override
		public Boolean showWorldTypeColumn()
		{
			return false;
		}

		@Override
		public Boolean showTierColumn()
		{
			return false;
		}

		@Override
		public Boolean showDeadTimeColumn()
		{
			return false;
		}

		@Override
		public Boolean showFoundByColumn()
		{
			return false;
		}

		@Override
		public boolean isShortestPathPluginAvailable()
		{
			return NearestStarModule.this.isShortestPathPluginAvailable();
		}

		@Override
		public List<StarLocationDetails> getCurrentPlayerLocations()
		{
			return Collections.emptyList();
		}

		@Override
		public int getCurrentWorldId()
		{
			return client.getWorld();
		}

		@Override
		public void onWorldHopRequest(WorldHopRequest request)
		{
			//
		}

		@Override
		public void onShowWorldPointOnWorldMapRequested(ShowStarOnWorldMapRequested showStarOnWorldMapRequested)
		{
			//
		}

		@Override
		public void onRouteViaShortestPathRequested(RouteViaShortestPathRequested routeViaShortestPathRequested)
		{
			//
		}
	}
}
