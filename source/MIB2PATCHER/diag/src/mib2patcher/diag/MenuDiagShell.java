package mib2patcher.diag;

/**
 * Shell test of the MIB2-Patcher screen: can the HMI run a command on the RCC
 * (where patcher.sh runs), and which SD and USB paths do both sides see. New
 * class, not part of lsd.jxe.
 *
 * Writes the output to /mnt/persist/menudiag_exec.txt and the exit code to
 * the log. Runs in its own thread, so the HMI never waits for it.
 */
final class MenuDiagShell implements Runnable {

    private static final String COMMAND = "PATH=/proc/boot:/bin:/usr/bin:/sbin:/usr/sbin; export PATH; "
            + "{ echo mmx; date; ls -d /fs/sd* /fs/usb* /net/rcc/fs/* ; "
            + "echo rcc; on -f rcc /bin/echo hello from rcc; on -f rcc /bin/ls /fs ; } > "
            + MenuDiag.EXEC_FILE + " 2>&1";

    private MenuDiagShell() {
    }

    static void start() {
        Thread thread = new Thread(new MenuDiagShell(), "MenuDiagShell");
        thread.setDaemon(true);
        thread.start();
    }

    public void run() {
        try {
            Process process = Runtime.getRuntime().exec(new String[] {"/bin/sh", "-c", COMMAND});
            int code = process.waitFor();
            MenuDiag.log("shell test exit " + code + ", output in " + MenuDiag.EXEC_FILE);
            MenuDiag.setText(MenuDiag.TEXT_EXEC, "Shell test: exit " + code);
        } catch (Throwable t) {
            MenuDiag.log("shell test failed", t);
            MenuDiag.setText(MenuDiag.TEXT_EXEC, "Shell test: failed");
        }
    }
}
