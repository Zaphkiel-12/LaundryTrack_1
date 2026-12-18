package laundrytrack;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dialog;
import java.awt.KeyboardFocusManager;
import java.awt.Window;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import javax.swing.JDialog;
import javax.swing.SwingUtilities;

/** Runs a server call outside the screen thread, and shows "Please wait..." when it takes longer than a moment. */
final class Wait {
    private Wait() {}

    static <T> T run(Callable<T> work) throws Exception {
        if (!SwingUtilities.isEventDispatchThread()) return work.call();
        FutureTask<T> task = new FutureTask<>(work);
        Window w = KeyboardFocusManager.getCurrentKeyboardFocusManager().getActiveWindow();
        JDialog d = new JDialog(w, "LaundryTrack", Dialog.ModalityType.APPLICATION_MODAL);
        Thread t = new Thread(() -> { task.run(); SwingUtilities.invokeLater(d::dispose); }, "api-call");
        t.setDaemon(true); t.start();
        try {
            return task.get(300, TimeUnit.MILLISECONDS);
        } catch (TimeoutException slow) {
            Ui.CssPanel p = Ui.panel(new BorderLayout(), "card"); p.setOpaque(true); p.setBackground(Color.WHITE);
            p.add(Ui.label("Please wait...", "text"));
            d.setUndecorated(true); d.setContentPane(p); d.pack(); d.setLocationRelativeTo(w);
            d.setVisible(true); // closes itself when the work is done
            try { return task.get(); } catch (ExecutionException e) { throw unwrap(e); }
        } catch (ExecutionException e) { throw unwrap(e); }
    }

    private static Exception unwrap(ExecutionException e) {
        return e.getCause() instanceof Exception x ? x : new RuntimeException(e.getCause());
    }
}
