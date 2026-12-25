package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXCircularProgressIndicator;
import io.github.leewyatt.rxcontrols.RXTreeView;
import io.github.leewyatt.rxcontrols.internal.TreeViewAccess;
import io.github.leewyatt.rxcontrols.internal.i18n.Translations;
import io.github.leewyatt.rxcontrols.internal.tree.TreeRow;
import io.github.leewyatt.rxcontrols.internal.tree.TreeRows;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import javafx.css.PseudoClass;
import javafx.geometry.Insets;
import javafx.scene.AccessibleAction;
import javafx.scene.AccessibleRole;
import javafx.scene.control.Label;
import javafx.scene.control.TreeItem;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;

/**
 * The last row of an open branch that is not complete. It says that children are on their way,
 * or acts as a button that loads more or tries again.
 *
 * @param <T> the value type of the tree items
 */
final class TreeStatusRow<T> extends HBox {

    private static final PseudoClass LOADING_PSEUDO_CLASS = PseudoClass.getPseudoClass("loading");
    private static final PseudoClass FAILED_PSEUDO_CLASS = PseudoClass.getPseudoClass("failed");
    private static final PseudoClass FOCUSED_PSEUDO_CLASS = PseudoClass.getPseudoClass("focused");

    private final RXTreeView<T> view;
    private final TreeRows<T> rows;
    private final Region errorIcon = new Region();
    private final RXCircularProgressIndicator loadingIndicator = new RXCircularProgressIndicator();
    private final StackPane icon = new StackPane(errorIcon, loadingIndicator);
    private final StackPane iconWrapper = new StackPane(icon);
    private final Label message = new Label();
    private final Label action = new Label();

    // Null while the row is parked.
    private TreeItem<T> branch;

    TreeStatusRow(RXTreeView<T> view) {
        this.view = view;
        rows = TreeViewAccess.rows(view);
        getStyleClass().add("status-row");
        setManaged(false);
        setAccessibleRole(AccessibleRole.BUTTON);
        errorIcon.getStyleClass().add("error-icon");
        RXSizing.lockToPrefSize(errorIcon);
        loadingIndicator.getStyleClass().add("loading-indicator");
        RXSizing.lockToPrefSize(loadingIndicator);
        icon.getStyleClass().add("icon");
        RXSizing.lockToPrefSize(icon);
        iconWrapper.getStyleClass().add("icon-wrapper");
        RXSizing.lockToPrefSize(iconWrapper);
        message.getStyleClass().add("message");
        action.getStyleClass().add("action");
        // In a narrow view the message is shortened, not what the row does.
        action.setMinWidth(Region.USE_PREF_SIZE);
        getChildren().addAll(iconWrapper, message, action);
    }

    /**
     * Returns the branch the row belongs to.
     *
     * @return the branch, or {@code null} while the row is not in use
     */
    TreeItem<T> branch() {
        return branch;
    }

    /**
     * Shows a status row of the tree.
     *
     * @param row    the row
     * @param indent the width in front of the arrow column
     */
    void show(TreeRow<T> row, double indent) {
        branch = row.item();
        TreeRow.Kind kind = rows.loads().shownKindOf(row);
        boolean loading = kind == TreeRow.Kind.LOADING;
        boolean failed = kind == TreeRow.Kind.FAILED;
        pseudoClassStateChanged(LOADING_PSEUDO_CLASS, loading);
        pseudoClassStateChanged(FAILED_PSEUDO_CLASS, failed);
        loadingIndicator.setVisible(loading);
        errorIcon.setVisible(failed);
        String told = loading ? view.getLoadingText() : failed ? view.getLoadFailedText() : null;
        String offered = failed ? textOrDefault(view.getRetryButtonText(), "RXTreeView.retryButton")
                : kind == TreeRow.Kind.MORE
                ? textOrDefault(view.getLoadMoreButtonText(), "RXTreeView.loadMoreButton") : null;
        show(message, told);
        show(action, offered);
        setAccessibleText(loading ? textOrDefault(told, "RXTreeView.loading")
                : message.isVisible() && action.isVisible() ? told + ", " + offered
                : message.getText() + action.getText());
        Insets margin = HBox.getMargin(iconWrapper);
        if (margin == null || margin.getLeft() != indent) {
            HBox.setMargin(iconWrapper, new Insets(0.0, 0.0, 0.0, indent));
        }
        setVisible(true);
    }

    /** A row says what a click does, and has a name: {@code null} and empty texts use the default. */
    private static String textOrDefault(String text, String defaultKey) {
        return text == null || text.isEmpty() ? Translations.text(defaultKey) : text;
    }

    private static void show(Label label, String text) {
        boolean shown = text != null && !text.isEmpty();
        label.setText(shown ? text : "");
        label.setVisible(shown);
        label.setManaged(shown);
    }

    /**
     * Shows whether the keyboard cursor is on the row.
     *
     * @param cursor whether it is
     */
    void updateCursor(boolean cursor) {
        pseudoClassStateChanged(FOCUSED_PSEUDO_CLASS, cursor);
    }

    /**
     * Hides the row until it is needed again.
     */
    void park() {
        branch = null;
        setVisible(false);
        loadingIndicator.setVisible(false);
        updateCursor(false);
    }

    /**
     * Loads more or tries again; does nothing while the branch loads.
     */
    void act() {
        if (branch != null) {
            rows.loads().loadMore(branch);
        }
    }

    /** {@inheritDoc} */
    @Override
    public void executeAccessibleAction(AccessibleAction action, Object... parameters) {
        // A node that is no button ignores it.
        if (action == AccessibleAction.FIRE) {
            act();
        } else {
            super.executeAccessibleAction(action, parameters);
        }
    }
}
