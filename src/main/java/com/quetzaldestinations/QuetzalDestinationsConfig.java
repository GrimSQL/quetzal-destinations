package com.quetzaldestinations;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;

@ConfigGroup(QuetzalDestinationsConfig.GROUP)
public interface QuetzalDestinationsConfig extends Config
{
    String GROUP = "quetzaldestinations";

    @ConfigItem(
        position = 0,
        keyName = "listHighlightsMap",
        name = "List highlights map",
        description = "Highlight the matching map icon when you hover over a destination in the list."
    )
    default boolean listHighlightsMap()
    {
        return true;
    }

    @ConfigItem(
        position = 1,
        keyName = "mapHighlightsList",
        name = "Map highlights list",
        description = "Highlight the matching row when you hover over an icon on the map."
    )
    default boolean mapHighlightsList()
    {
        return true;
    }

    @ConfigItem(
        position = 2,
        keyName = "scrollToHighlightedRow",
        name = "Scroll to highlighted row",
        description = "Scroll the list to a hovered map destination. Requires Map highlights list."
    )
    default boolean scrollToHighlightedRow()
    {
        return true;
    }

    @ConfigItem(
        position = 3,
        keyName = "showLockedDestinations",
        name = "Show locked destinations",
        description = "Include locked destinations in the list."
    )
    default boolean showLockedDestinations()
    {
        return true;
    }
}
