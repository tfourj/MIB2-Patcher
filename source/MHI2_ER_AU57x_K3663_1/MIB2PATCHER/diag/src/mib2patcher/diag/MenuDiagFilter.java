package mib2patcher.diag;

import de.audi.atip.hmi.event.KeyEvent;
import de.audi.atip.hmi.event.RunnableEvent;
import de.audi.atip.hmi.event.StateMachineEvent;
import de.esolutions.fw.util.commons.job.BaseJobFilter;
import de.esolutions.fw.util.commons.job.Job;

/**
 * Sits in the HMI event queue, like MENUSCREEN's key filter. New class, not
 * part of lsd.jxe.
 *
 * - SK_SE while MENU shows: opens the MIB2-Patcher screen.
 * - BACK or MENU while the MIB2-Patcher screen shows: closes it. BACK is
 *   dropped, MENU goes on to the state machine.
 * - Logs the soft key events (SK_NW to SK_SE) and soft key presses (HMI keys
 *   9 to 12) with the screen they came on.
 *
 * Every HMI event passes here, so the checks are cheap and never throw.
 */
final class MenuDiagFilter extends BaseJobFilter {

    // de.audi.atip.hmi.event.KeyEvent soft keys
    private static final int FIRST_SOFT_KEY = 9;
    private static final int LAST_SOFT_KEY = 12;

    public void enqueue(Job job, int priority) {
        Runnable after = null;
        boolean drop = false;
        try {
            Object payload = job.getPayload();
            if (payload instanceof StateMachineEvent) {
                StateMachineEvent event = (StateMachineEvent) payload;
                int id = event.getSMEventID();
                final int terminal = event.getStateMachineID();
                if (id >= MenuDiag.SK_NW && id <= MenuDiag.SK_SE) {
                    MenuDiag.log("SM event " + id + " terminal " + terminal + " screen " + MenuDiag.currentScreen());
                }
                if (id == MenuDiag.SK_SE && MenuDiag.currentScreen() == MenuDiag.SCREEN_MENU) {
                    after = new Runnable() {
                        public void run() {
                            MenuDiag.open(terminal, "MENU soft key");
                        }
                    };
                } else if ((id == MenuDiag.HK_RETURN || id == MenuDiag.HK_MENU) && MenuDiag.isShowing(terminal)) {
                    final String key = id == MenuDiag.HK_RETURN ? "BACK" : "MENU";
                    after = new Runnable() {
                        public void run() {
                            MenuDiag.close(terminal, key);
                        }
                    };
                    drop = id == MenuDiag.HK_RETURN;
                }
            } else if (payload instanceof KeyEvent) {
                int key = ((KeyEvent) payload).getKeyCode();
                if (key >= FIRST_SOFT_KEY && key <= LAST_SOFT_KEY) {
                    MenuDiag.log("soft key " + key + " screen " + MenuDiag.currentScreen());
                }
            }
        } catch (Throwable t) {
            MenuDiag.log("filter failed", t);
        }
        if (!drop) {
            super.enqueue(job, priority);
        }
        if (after != null) {
            // A RunnableEvent runs on the HMI event thread, right after the key's event
            super.enqueue(new Job(new RunnableEvent(after)), priority);
        }
    }
}
