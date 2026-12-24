/*
 * Ported from MediaText.java of mib-cluster-map
 * (https://github.com/MacsInSpace/mib-cluster-map).
 *
 * Copyright (c) 2026 MacsInSpace and contributors
 * Copyright (c) 2026 TfourJ
 *
 * This program is free software: you can redistribute it and/or modify it
 * under the terms of the GNU General Public License as published by the Free
 * Software Foundation, either version 3 of the License, or (at your option)
 * any later version. See LICENSE.
 */
package mib2patcher.clustermedia;

import de.audi.atip.base.IFrameworkAccess;
import de.audi.atip.hmi.HMIService;
import de.audi.atip.hmi.event.EventDispatcher;
import de.audi.atip.hmi.event.RunnableEvent;
import mib2patcher.Log;
import mib2patcher.Module;
import mib2patcher.Option;

/**
 * Cluster Song Title: the cockpit's CarPlay media screen shows the song
 * title in its tab instead of "Media". New class, not part of lsd.jxe.
 * Reimplements the media text of mib-cluster-map
 * (github.com/MacsInSpace/mib-cluster-map, GPLv3); MediaTab has the details.
 *
 * A background thread asks for a round every 0.5 s while the module is on or
 * a screen still holds our texts, and every 2 s otherwise. Each round runs on
 * the HMI thread, which owns the screens and models, one at a time. The stock
 * "Media" may show for up to 0.5 s when the screen is built.
 */
public final class ClusterMedia extends Module {

    private static final int OFF = 0;
    private static final int ON = 1;
    // Lets the HMI finish starting before the first round
    private static final long START_DELAY_MS = 20000;
    private static final long ROUND_MS = 500;
    private static final long IDLE_MS = 2000;
    // A posted round that never ran is asked for again after this
    private static final long STUCK_MS = 5000;
    private static final long ERROR_DELAY_MS = 10000;

    private static final ClusterMedia INSTANCE = new ClusterMedia();

    private final Option format;
    private final Option plainRows;
    private final Option blankHeader;
    private final Option[] options;

    private Thread worker;
    private MediaTab tab;
    private volatile boolean pending;
    private long pendingSince;

    private ClusterMedia() {
        super("clustermedia", "Cluster Song Title", false, APPLY_NOW);
        this.format = new Option("format", "Tab shows", new String[] {"title", "artist_title"},
                new String[] {"Title", "Artist - Title"}, MediaTab.FORMAT_TITLE);
        this.plainRows = new Option("plain_rows", "Hide Track, Artist, Album", new String[] {"off", "on"},
                new String[] {"Off", "On"}, ON);
        this.blankHeader = new Option("blank_header", "Hide Apple CarPlay line", new String[] {"off", "on"},
                new String[] {"Off", "On"}, OFF);
        this.options = new Option[] {this.format, this.plainRows, this.blankHeader};
    }

    public static ClusterMedia get() {
        return INSTANCE;
    }

    public String[] getDescription() {
        return new String[] {"Song title in the cluster's media tab", "instead of Media during CarPlay"};
    }

    protected String clusterMapOverlap() {
        return "changes the cluster's media tab";
    }

    public Option[] getOptions() {
        return this.options;
    }

    /** Starts the background thread at HMI start. Only the first call counts. Never throws. */
    public static void start(final IFrameworkAccess framework) {
        try {
            synchronized (INSTANCE) {
                if (INSTANCE.worker != null || framework == null) {
                    return;
                }
                INSTANCE.tab = new MediaTab(framework);
                INSTANCE.worker = new Thread(new Runnable() {
                    public void run() {
                        INSTANCE.loop(framework);
                    }
                }, "Mib2PatcherClusterMedia");
                INSTANCE.worker.setDaemon(true);
                INSTANCE.worker.setPriority(Thread.MIN_PRIORITY);
                INSTANCE.worker.start();
            }
        } catch (Throwable t) {
            Log.log("clustermedia: start failed", t);
        }
    }

    private void loop(IFrameworkAccess framework) {
        sleep(START_DELAY_MS);
        Runnable round = new Runnable() {
            public void run() {
                try {
                    ClusterMedia module = ClusterMedia.this;
                    tab.round(isOn(), format.getIndex(module), plainRows.getIndex(module) == ON,
                            blankHeader.getIndex(module) == ON);
                } finally {
                    pending = false;
                }
            }
        };
        while (true) {
            try {
                long now = System.currentTimeMillis();
                boolean busy = isOn() || this.tab.isChanged();
                if (this.pending && (now - this.pendingSince > STUCK_MS || now < this.pendingSince)) {
                    this.pending = false;
                }
                if (busy && !this.pending) {
                    this.pending = true;
                    this.pendingSince = now;
                    post(framework, round);
                }
                sleep(busy ? ROUND_MS : IDLE_MS);
            } catch (Throwable t) {
                Log.log("clustermedia: round not posted", t);
                this.pending = false;
                sleep(ERROR_DELAY_MS);
            }
        }
    }

    /** Runs work on the HMI thread, as the stock HMI posts its own runnables. */
    private void post(IFrameworkAccess framework, Runnable work) {
        HMIService hmi = framework.getHMIService();
        EventDispatcher dispatcher = hmi == null ? null : hmi.getEventDispatcher();
        if (dispatcher == null) {
            this.pending = false;
            return;
        }
        dispatcher.postEvent(new RunnableEvent(work));
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            // Go on
        }
    }
}
