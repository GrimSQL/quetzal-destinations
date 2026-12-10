package com.quetzaldestinations;

import net.runelite.client.RuneLite;
import net.runelite.client.externalplugins.ExternalPluginManager;

public final class QuetzalDestinationsLauncher
{
    public static void main(String[] args) throws Exception
    {
        ExternalPluginManager.loadBuiltin(QuetzalDestinationsPlugin.class);
        RuneLite.main(args);
    }
}
