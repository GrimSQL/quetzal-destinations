package com.quetzaldestinations;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.runelite.api.Client;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.ScriptEvent;
import net.runelite.api.ScriptEventBuilder;
import net.runelite.api.events.ClientTick;
import net.runelite.api.events.MenuEntryAdded;
import net.runelite.api.events.ScriptPreFired;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.JavaScriptCallback;
import net.runelite.api.widgets.Widget;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.eventbus.EventBus;
import net.runelite.client.events.ConfigChanged;

public final class QuetzalDestinationsTest
{
    public static void main(String[] args) throws Exception
    {
        verifyInterface(InterfaceID.QuetzalMenu.ICONS, InterfaceID.TOPLEVEL, InterfaceID.Toplevel.SIDE);
        verifyInterface(InterfaceID.QuetzalwhistleMenu.ICONS, InterfaceID.TOPLEVEL_PRE_EOC,
            InterfaceID.ToplevelPreEoc.SIDE_CONTAINER);
        verifyInterface(InterfaceID.QuetzalMenu.ICONS, InterfaceID.TOPLEVEL_OSRS_STRETCH,
            InterfaceID.ToplevelOsrsStretch.SIDE_CONTAINER);
        System.out.println("Verified native destination widget actions, highlight scripts, scrolling, and cleanup.");
    }

    private static void verifyInterface(int mapId, int layout, int sidebarId) throws Exception
    {
        TestWidget sidebar = new TestWidget(sidebarId, -1);
        TestWidget existing = sidebar.append();
        TestWidget icons = new TestWidget(mapId, -1);
        TestWidget guild = addIcon(icons, "Hunter Guild", true, false);
        addIcon(icons, "<col=ff981f>Aldarin</col>", true, false);
        addIcon(icons, "Civitas illa Fortis", true, true);
        addIcon(icons, "Cam Torum Entrance", false, false);
        for (char letter = 'I'; letter <= 'Z'; letter++)
        {
            addIcon(icons, letter + " destination", true, false);
        }
        Widget lastIcon = icons.children[icons.children.length - 1];
        List<Object[]> scripts = new ArrayList<>();
        Client client = proxy(Client.class, (unused, method, args) ->
        {
            switch (method.getName())
            {
                case "getTopLevelInterfaceId": return layout;
                case "getWidget":
                    int id = (int) args[0];
                    return id == sidebarId ? sidebar.widget : (id == mapId ? icons.widget : null);
                case "createScriptEventBuilder":
                    Object[] script = (Object[]) args[0];
                    return proxy(ScriptEventBuilder.class, (builder, build, ignored) ->
                        proxy(ScriptEvent.class, (event, run, params) -> { scripts.add(script); return null; }));
                default: throw new AssertionError(method);
            }
        });
        ClientThread thread = new ClientThread()
        {
            @Override
            public void invoke(Runnable action)
            {
                action.run();
            }

            @Override
            public void invokeLater(Runnable action)
            {
                action.run();
            }
        };
        TestConfig config = new TestConfig();
        QuetzalDestinationsPlugin plugin = new QuetzalDestinationsPlugin();
        inject(plugin, "client", client);
        inject(plugin, "clientThread", thread);
        inject(plugin, "config", config);
        check(sidebar.children.length == 1, "The fixture must start with an unrelated child");
        plugin.onClientTick(new ClientTick());

        Widget guildRow = sidebar.findLabel(" Hunter Guild");
        check(guildRow.getActions()[0].equals("Hunter Guild"), "The row must provide a native menu option");
        check(sidebar.findLabel(" Cam Torum Entrance").getActions() == null, "A locked row must not provide travel");
        check(sidebar.findLabel(" Civitas illa Fortis").getActions() == null, "The current site must not provide travel");
        check(sidebar.findLabel(" Aldarin").getIndex() < guildRow.getIndex(), "Names must be cleaned and sorted");

        Object[] highlight = sidebar.child(guildRow).listener("OnMouseRepeatListener");
        check(highlight[0].equals(5011) && highlight[1].equals(mapId) && highlight[2].equals(guild.index),
            "Native hover must reference the original map child");
        check(guild.widget.getOnOpListener()[0].equals(5013), "Original map scripts must never be replaced");
        callback(sidebar.child(guildRow), "OnMouseOverListener", 0);
        callback(sidebar.child(guildRow), "OnMouseLeaveListener", 0);
        check(scripts.size() == 1 && scripts.get(0)[0].equals(5012) && scripts.get(0)[2].equals(guild.index),
            "Leaving the row must clear the original map highlight");

        MenuEntry entry = menuEntry().setType(MenuAction.CC_OP).setIdentifier(1)
            .setParam1(sidebarId).setParam0(guildRow.getIndex());
        plugin.onMenuEntryAdded(new MenuEntryAdded(entry));
        check(entry.getType() == MenuAction.CC_OP && entry.getIdentifier() == 1, "Keep the normal widget operation");
        check(entry.getParam1() == mapId && entry.getParam0() == guild.index, "A click must target the original map child");

        MenuEntry unrelated = menuEntry().setType(MenuAction.CC_OP).setIdentifier(1)
            .setParam1(sidebarId).setParam0(existing.index);
        plugin.onMenuEntryAdded(new MenuEntryAdded(unrelated));
        check(unrelated.getParam1() == sidebarId, "Do not touch unrelated sidebar actions");

        Widget panelBackground = sidebar.children[1];
        callback(sidebar.child(panelBackground), "OnScrollWheelListener", 2);
        plugin.onClientTick(new ClientTick());
        check(sidebar.findLabel(" Aldarin") == null, "Wheel scrolling must expose additional destinations");
        check(sidebar.findLabel(" K destination") != null, "Wheel scrolling must preserve the viewport");

        EventBus events = new EventBus();
        events.register(plugin);
        events.post(scriptEvent(5011, guildRow));
        plugin.onClientTick(new ClientTick());
        check(sidebar.findLabel(" Z destination") == null, "Sidebar hover events must not change the scroll");
        events.post(scriptEvent(5011, lastIcon));
        plugin.onClientTick(new ClientTick());
        Widget lastRow = sidebar.findLabel(" Z destination");
        check(lastRow != null && lastRow.getTextColor() == 0xFFFFFF,
            "Hovering an off-screen icon must scroll its row into view and highlight it");
        events.post(scriptEvent(5011, guild.widget));
        events.post(scriptEvent(5012, lastIcon));
        plugin.onClientTick(new ClientTick());
        guildRow = sidebar.findLabel(" Hunter Guild");
        check(guildRow.getTextColor() == 0xFFFFFF, "Leaving the old icon must not clear the new selection");
        events.post(scriptEvent(5012, guild.widget));
        plugin.onClientTick(new ClientTick());
        check(guildRow.getTextColor() == 0xFFB459, "Leaving the map icon must restore the row colour");

        ConfigChanged change = new ConfigChanged();
        change.setGroup(QuetzalDestinationsConfig.GROUP);
        config.autoScroll = false;
        events.post(change);
        plugin.onClientTick(new ClientTick());
        events.post(scriptEvent(5011, lastIcon));
        plugin.onClientTick(new ClientTick());
        check(sidebar.findLabel(" Z destination") == null, "Map hover must respect disabled auto-scroll");
        events.post(scriptEvent(5011, guild.widget));
        plugin.onClientTick(new ClientTick());
        check(sidebar.findLabel(" Hunter Guild").getTextColor() == 0xFFFFFF,
            "Map hover should still highlight visible rows without auto-scroll");

        config.mapHighlightsList = false;
        config.listHighlightsMap = false;
        config.showLocked = false;
        events.post(change);
        plugin.onClientTick(new ClientTick());
        callback(sidebar.child(sidebar.children[1]), "OnScrollWheelListener", -100);
        check(sidebar.findLabel(" Aldarin") != null, "Manual scrolling must remain available");
        events.post(scriptEvent(5011, guild.widget));
        plugin.onClientTick(new ClientTick());
        guildRow = sidebar.findLabel(" Hunter Guild");
        check(guildRow.getTextColor() == 0xFFB459, "Map hover must respect disabled row highlighting");
        check(sidebar.child(guildRow).listener("OnMouseRepeatListener") == null,
            "List hover must respect disabled icon highlighting");
        check(sidebar.findLabel(" Cam Torum Entrance") == null, "The list must omit locked sites when configured");
        check(sidebar.findLabel(" Civitas illa Fortis") != null, "Hiding locked sites must preserve the current site");

        icons.hidden = true;
        plugin.onClientTick(new ClientTick());
        check(sidebar.children.length == 1 && sidebar.children[0] == existing.widget,
            "Closing the map must only remove the plugin's own widgets");
    }

    private static ScriptPreFired scriptEvent(int id, Widget source)
    {
        ScriptPreFired event = new ScriptPreFired(id);
        event.setScriptEvent(proxy(ScriptEvent.class, (unused, method, args) -> source));
        return event;
    }

    private static TestWidget addIcon(TestWidget icons, String name, boolean unlocked, boolean current)
    {
        TestWidget icon = icons.append();
        icon.values.put("Actions", new String[]{name});
        icon.values.put("OnOpListener", new Object[]{5013, ScriptEvent.WIDGET_ID, ScriptEvent.WIDGET_INDEX,
            1, 2, unlocked ? 1 : 0, 3, 4, 5, 6, 7, current ? 1 : 0});
        return icon;
    }

    private static void callback(TestWidget widget, String name, int mouseY)
    {
        JavaScriptCallback handler = (JavaScriptCallback) widget.listener(name)[0];
        handler.run(proxy(ScriptEvent.class, (event, method, args) -> mouseY));
    }

    private static MenuEntry menuEntry()
    {
        Map<String, Object> values = new HashMap<>();
        return proxy(MenuEntry.class, (entry, method, args) ->
        {
            String name = method.getName();
            if (name.startsWith("set"))
            {
                values.put(name.substring(3), args[0]);
                return entry;
            }
            return values.get(name.substring(3));
        });
    }

    private static void inject(QuetzalDestinationsPlugin plugin, String name, Object value) throws Exception
    {
        Field field = QuetzalDestinationsPlugin.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(plugin, value);
    }

    private static <T> T proxy(Class<T> type, InvocationHandler handler)
    {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, handler));
    }

    private static void check(boolean condition, String message)
    {
        if (!condition)
        {
            throw new AssertionError(message);
        }
    }

    private static final class TestConfig implements QuetzalDestinationsConfig
    {
        boolean autoScroll = true;
        boolean mapHighlightsList = true;
        boolean listHighlightsMap = true;
        boolean showLocked = true;

        @Override public boolean scrollToHighlightedRow() { return autoScroll; }
        @Override public boolean mapHighlightsList() { return mapHighlightsList; }
        @Override public boolean listHighlightsMap() { return listHighlightsMap; }
        @Override public boolean showLockedDestinations() { return showLocked; }
    }

    private static final class TestWidget
    {
        final Widget widget;
        final int index;
        final Map<String, Object> values = new HashMap<>();
        final Map<Widget, TestWidget> fixtures = new java.util.IdentityHashMap<>();
        Widget[] children = new Widget[0];
        boolean hidden;

        TestWidget(int id, int index)
        {
            this.index = index;
            widget = proxy(Widget.class, (self, method, args) ->
            {
                switch (method.getName())
                {
                    case "getId": return id;
                    case "getIndex": return index;
                    case "getWidth": return 190;
                    case "getHeight": return 261;
                    case "getItemId": return -1;
                    case "isHidden": return hidden;
                    case "createChild": return append().widget;
                    case "getChild": return children[(int) args[0]];
                    case "getChildren":
                    case "getDynamicChildren": return children;
                    case "setChildren":
                        children = args[0] == null ? new Widget[0] : (Widget[]) args[0];
                        return null;
                    case "setAction":
                        values.put("Actions", new String[]{(String) args[1]});
                        return null;
                    case "revalidate": return null;
                    default:
                        String name = method.getName();
                        if (name.startsWith("set"))
                        {
                            values.put(name.substring(3), args[0]);
                            return self;
                        }
                        return values.get(name.substring(3));
                }
            });
        }

        TestWidget append()
        {
            int index = children.length;
            TestWidget child = new TestWidget(widget.getId(), index);
            children = Arrays.copyOf(children, index + 1);
            children[index] = child.widget;
            fixtures.put(child.widget, child);
            return child;
        }

        TestWidget child(Widget widget)
        {
            return fixtures.get(widget);
        }

        Object[] listener(String name)
        {
            return (Object[]) values.get(name);
        }

        Widget findLabel(String label)
        {
            return Arrays.stream(children).filter(child -> child != null && label.equals(child.getText()))
                .findFirst().orElse(null);
        }
    }
}
