package com.quetzaldestinations;

import com.google.inject.Provides;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.ScriptEvent;
import net.runelite.api.events.ClientTick;
import net.runelite.api.events.MenuEntryAdded;
import net.runelite.api.events.ScriptPreFired;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;

@PluginDescriptor(
    name = "Quetzal Destinations",
    description = "List and select Varlamore destinations beside the Quetzal map",
    tags = {"quetzal", "varlamore", "travel", "whistle"}
)
public final class QuetzalDestinationsPlugin extends Plugin
{
    @Inject private Client client;
    @Inject private ClientThread clientThread;
    @Inject private QuetzalDestinationsConfig config;

    private QuetzalDestinationList list;
    private boolean rebuildList;

    @Provides
    QuetzalDestinationsConfig provideConfig(ConfigManager manager)
    {
        return manager.getConfig(QuetzalDestinationsConfig.class);
    }

    @Override
    protected void shutDown()
    {
        clientThread.invoke(this::closeList);
    }

    @Subscribe
    public void onClientTick(ClientTick event)
    {
        QuetzalMap map = QuetzalMap.read(client, config);
        Widget parent = map == null ? null : sidebar();
        if (parent == null || parent.isHidden())
        {
            closeList();
            return;
        }

        if (list == null || rebuildList || !list.matches(parent, map))
        {
            int scroll = list != null && list.sameMap(map) ? list.scroll() : 0;
            closeList();
            list = new QuetzalDestinationList(client, clientThread, parent, map, scroll, config);
            rebuildList = false;
        }
        list.syncMapHover();
    }

    @Subscribe
    public void onScriptPreFired(ScriptPreFired event)
    {
        int scriptId = event.getScriptId();
        if (list == null || (scriptId != QuetzalMap.HIGHLIGHT_SCRIPT && scriptId != QuetzalMap.CLEAR_HIGHLIGHT_SCRIPT)
            || !config.mapHighlightsList())
        {
            return;
        }

        ScriptEvent script = event.getScriptEvent();
        if (script != null)
        {
            list.onMapHover(script.getSource(), scriptId == QuetzalMap.HIGHLIGHT_SCRIPT);
        }
    }

    @Subscribe
    public void onConfigChanged(ConfigChanged event)
    {
        if (QuetzalDestinationsConfig.GROUP.equals(event.getGroup()))
        {
            clientThread.invoke(() ->
            {
                rebuildList = true;
            });
        }
    }

    @Subscribe
    public void onMenuEntryAdded(MenuEntryAdded event)
    {
        MenuEntry entry = event.getMenuEntry();
        if (list != null && entry.getType() == MenuAction.CC_OP && entry.getIdentifier() == 1)
        {
            list.redirect(entry);
        }
    }

    private Widget sidebar()
    {
        switch (client.getTopLevelInterfaceId())
        {
            case InterfaceID.TOPLEVEL:
                return client.getWidget(InterfaceID.Toplevel.SIDE);
            case InterfaceID.TOPLEVEL_PRE_EOC:
                return client.getWidget(InterfaceID.ToplevelPreEoc.SIDE_CONTAINER);
            case InterfaceID.TOPLEVEL_OSRS_STRETCH:
                return client.getWidget(InterfaceID.ToplevelOsrsStretch.SIDE_CONTAINER);
            default:
                return null;
        }
    }

    private void closeList()
    {
        if (list != null)
        {
            list.close();
            list = null;
        }
    }
}
