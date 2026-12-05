package io.github.leewyatt.rxcontrols.carousel;

import io.github.leewyatt.rxcontrols.RXCarousel;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import javafx.css.PseudoClass;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;

import java.util.ArrayList;
import java.util.List;

/**
 * The default navigator for {@link RXCarousel}.
 *
 * <p>When the page count is within {@link #getMaxDots()} (default 20),
 * it displays one dot per page — clicking a dot jumps to that page.
 * When the page count exceeds that threshold, it automatically switches
 * to a compact mode: {@code [◄] 3 / 200 [►]} with arrow buttons for
 * navigation.</p>
 */
public class DefaultNavigator implements CarouselNavigator {

    private static final PseudoClass SELECTED = PseudoClass.getPseudoClass("selected");
    private static final int DEFAULT_MAX_DOTS = 20;

    private int maxDots = DEFAULT_MAX_DOTS;
    private StackPane navigator;
    private HBox dotIndicator;
    private final List<Region> dots = new ArrayList<>();
    private int currentIndex = -1;
    private RXCarousel carousel;

    // Compact mode: [◄] label [►]
    private HBox compactNavigator;
    private Label compactLabel;
    private boolean usingCompact;

    /**
     * Creates a default navigator.
     */
    public DefaultNavigator() {
    }

    /**
     * Returns the maximum number of dots before this navigator switches
     * to compact mode.
     *
     * @return the maximum dot count
     */
    public int getMaxDots() {
        return maxDots;
    }

    /**
     * Sets the maximum number of dots. Set to 0 to always use compact mode.
     *
     * @param maxDots the maximum dot count
     */
    public void setMaxDots(int maxDots) {
        this.maxDots = maxDots;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Node createNode(RXCarousel carousel) {
        this.carousel = carousel;

        dotIndicator = new HBox();
        dotIndicator.getStyleClass().add("dot-indicator");

        navigator = new StackPane(dotIndicator);
        navigator.getStyleClass().add("carousel-navigator");
        navigator.setPickOnBounds(false);

        return navigator;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void onPageChanged(int oldIndex, int newIndex, int pageCount) {
        if (navigator == null) {
            return;
        }

        if (pageCount > maxDots) {
            if (!usingCompact) {
                switchToCompact();
            }
            updateCompactLabel(newIndex, pageCount);
            currentIndex = newIndex;
            return;
        }

        if (usingCompact) {
            switchBackToDots();
        }

        rebuildDotsIfNeeded(pageCount);

        if (currentIndex >= 0 && currentIndex < dots.size()) {
            dots.get(currentIndex).pseudoClassStateChanged(SELECTED, false);
        }
        if (newIndex >= 0 && newIndex < dots.size()) {
            dots.get(newIndex).pseudoClassStateChanged(SELECTED, true);
        }
        currentIndex = newIndex;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void dispose() {
        dots.clear();
        dotIndicator = null;
        compactNavigator = null;
        compactLabel = null;
        navigator = null;
        carousel = null;
        currentIndex = -1;
        usingCompact = false;
    }

    private void rebuildDotsIfNeeded(int pageCount) {
        if (dots.size() == pageCount) {
            return;
        }

        dots.clear();
        dotIndicator.getChildren().clear();
        currentIndex = -1;

        for (int i = 0; i < pageCount; i++) {
            Region dot = new Region();
            dot.getStyleClass().add("dot");
            RXSizing.lockToPrefSize(dot);
            final int index = i;
            // Like the carousel's arrows, a dot answers the primary button only.
            dot.setOnMouseClicked(e -> {
                if (carousel != null && e.getButton() == MouseButton.PRIMARY) {
                    carousel.goToPage(index);
                }
            });
            dots.add(dot);
            dotIndicator.getChildren().add(dot);
        }
    }

    private void switchToCompact() {
        usingCompact = true;
        dots.clear();
        dotIndicator.getChildren().clear();

        if (compactNavigator == null) {
            Region previousArrow = new Region();
            previousArrow.getStyleClass().add("arrow");
            RXSizing.lockToPrefSize(previousArrow);

            Button previousButton = RXSizing.lockToPrefSize(new Button());
            previousButton.setGraphic(previousArrow);
            previousButton.getStyleClass().add("previous-button");
            previousButton.setOnAction(e -> {
                if (carousel != null) {
                    carousel.previous();
                }
            });

            Region nextArrow = new Region();
            nextArrow.getStyleClass().add("arrow");
            RXSizing.lockToPrefSize(nextArrow);

            Button nextButton = RXSizing.lockToPrefSize(new Button());
            nextButton.setGraphic(nextArrow);
            nextButton.getStyleClass().add("next-button");
            nextButton.setOnAction(e -> {
                if (carousel != null) {
                    carousel.next();
                }
            });

            compactLabel = new Label();

            compactNavigator = new HBox(6, previousButton, compactLabel, nextButton);
            compactNavigator.setAlignment(Pos.CENTER);
            compactNavigator.getStyleClass().add("compact-navigator");
        }
        navigator.getChildren().setAll(compactNavigator);
    }

    private void switchBackToDots() {
        usingCompact = false;
        currentIndex = -1;
        navigator.getChildren().setAll(dotIndicator);
        dotIndicator.getChildren().clear();
    }

    private void updateCompactLabel(int newIndex, int pageCount) {
        if (compactLabel != null) {
            if (pageCount == 0) {
                compactLabel.setText("");
            } else {
                compactLabel.setText((newIndex + 1) + " / " + pageCount);
            }
        }
    }
}
