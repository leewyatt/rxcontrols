package io.github.leewyatt.rxcontrols.internal;

import io.github.leewyatt.rxcontrols.RXTransferView;
import io.github.leewyatt.rxcontrols.internal.transfer.TransferModel;

/** Gives the installed skin access to the control's private assignment model. */
public final class TransferViewAccess {

    /** Retrieves the model without exposing mutable state in the control API. */
    public interface Bridge {
        /**
         * Resolves the model owned by a transfer view.
         * @param view the view
         * @param <T> item type
         * @param <K> key type
         * @return the model
         */
        <T, K> TransferModel<T, K> model(RXTransferView<T, K> view);
    }

    private static Bridge bridge;

    private TransferViewAccess() {
    }

    /**
     * Registers the control's accessor.
     * @param value the accessor
     */
    public static void install(Bridge value) {
        bridge = value;
    }

    /**
     * Retrieves a view's model.
     * @param view the view
     * @param <T> item type
     * @param <K> key type
     * @return the model
     */
    public static <T, K> TransferModel<T, K> model(RXTransferView<T, K> view) {
        return bridge.model(view);
    }
}
