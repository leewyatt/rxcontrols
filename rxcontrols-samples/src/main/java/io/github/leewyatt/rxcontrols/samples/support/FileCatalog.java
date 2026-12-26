package io.github.leewyatt.rxcontrols.samples.support;

import javafx.util.StringConverter;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;

/**
 * An in-memory catalog of fictional files shared by the search field examples.
 */
public final class FileCatalog {

    /**
     * A sample file identified by its full path within the catalog.
     *
     * @param folder the folder path using forward slashes
     * @param name the file name including its extension
     */
    public record SampleFile(String folder, String name) {

        /**
         * Returns the path displayed when this file is selected.
         *
         * @return the full catalog path
         */
        public String path() {
            return folder + "/" + name;
        }
    }

    /** Writes the chosen file's name into the search field. */
    public static final StringConverter<SampleFile> FILE_NAME = new StringConverter<>() {
        /** {@inheritDoc} */
        @Override
        public String toString(SampleFile file) {
            return file == null ? "" : file.name();
        }

        /** {@inheritDoc} */
        @Override
        public SampleFile fromString(String text) {
            return null;
        }
    };

    private static final long SEARCH_DELAY_MILLIS = 400;
    private static final Executor SEARCH_EXECUTOR = CompletableFuture.delayedExecutor(
            SEARCH_DELAY_MILLIS, TimeUnit.MILLISECONDS);
    private static final List<SampleFile> FILES = createFiles();

    private FileCatalog() {
    }

    /**
     * Searches sample paths in catalog order. The delay simulates a remote file search.
     *
     * @param query the file name, folder or extension to match
     * @return the matching files after the simulated delay
     */
    public static CompletionStage<List<SampleFile>> search(String query) {
        String needle = query.strip().toLowerCase(Locale.ROOT);
        return CompletableFuture.supplyAsync(() -> FILES.stream()
                .filter(file -> file.path().toLowerCase(Locale.ROOT).contains(needle))
                .toList(), SEARCH_EXECUTOR);
    }

    private static List<SampleFile> createFiles() {
        List<SampleFile> files = new ArrayList<>();
        addFolder(files, "Home/Moving",
                "Checklist.pdf", "Box labels.pdf", "Packing list.csv", "Room layout.pdf",
                "Furniture sizes.csv", "Unpacking order.txt", "Shelf measurements.csv", "Moving day notes.txt");
        addFolder(files, "Work/Meetings",
                "Checklist.pdf", "Agenda.txt", "Meeting notes.txt", "Action items.csv",
                "Room booking.csv", "Weekly recap.pdf", "Presentation outline.txt", "Discussion topics.txt");
        addFolder(files, "Home/Kitchen",
                "Shopping list.txt", "Pantry inventory.csv", "Meal planner.pdf", "Recipe index.csv",
                "Bread recipe.txt", "Freezer labels.pdf", "Kitchen timer guide.pdf", "Baking checklist.txt");
        addFolder(files, "Home/Garden",
                "Planting calendar.pdf", "Seed inventory.csv", "Watering schedule.csv", "Garden layout.pdf",
                "Pot sizes.csv", "Plant labels.pdf", "Garden notes.txt", "Tool checklist.txt");
        addFolder(files, "Home/Storage",
                "Box labels.pdf", "Shelf inventory.csv", "Closet layout.pdf", "Storage bin sizes.csv",
                "Seasonal items.txt", "Spare parts.csv", "Drawer labels.pdf", "Packing checklist.txt");
        addFolder(files, "Work/Office",
                "Supply inventory.csv", "Desk layout.pdf", "Printer guide.pdf", "Stationery order.csv",
                "Mailing labels.pdf", "Equipment checklist.txt", "Room directory.csv", "Office notes.txt");
        addFolder(files, "Work/Projects",
                "Timeline.pdf", "Milestones.csv", "Task list.csv", "Project notes.txt",
                "Handover checklist.pdf", "Review agenda.txt", "Progress report.pdf", "Delivery schedule.csv");
        addFolder(files, "Work/Templates",
                "Agenda.txt", "Meeting notes.txt", "Weekly planner.pdf", "Task list.csv",
                "Report outline.txt", "Calendar grid.pdf", "Inventory sheet.csv", "Review checklist.pdf");
        addFolder(files, "Learning/Classroom",
                "Lesson outline.txt", "Reading list.csv", "Worksheet.pdf", "Practice questions.txt",
                "Class timetable.csv", "Desk labels.pdf", "Supply checklist.txt", "Activity cards.pdf");
        addFolder(files, "Learning/Library",
                "Reading list.csv", "Shelf map.pdf", "Reading notes.txt", "Bookmark template.pdf",
                "Borrowing log.csv", "Reading planner.pdf", "Topic index.csv", "Shelf labels.pdf");
        addFolder(files, "Learning/Study",
                "Weekly planner.pdf", "Study notes.txt", "Flashcards.pdf", "Revision checklist.txt",
                "Practice log.csv", "Topic outline.txt", "Study schedule.csv", "Summary sheet.pdf");
        addFolder(files, "Learning/Workshop",
                "Session plan.pdf", "Materials list.csv", "Setup checklist.txt", "Table layout.pdf",
                "Activity outline.txt", "Tool inventory.csv", "Cleanup notes.txt", "Station labels.pdf");
        addFolder(files, "Hobbies/Crafts",
                "Paper sizes.csv", "Folding guide.pdf", "Pattern pieces.pdf", "Project notes.txt",
                "Ribbon lengths.csv", "Cutting checklist.txt", "Supply inventory.csv", "Gift tags.pdf");
        addFolder(files, "Hobbies/Photography",
                "Shot list.csv", "Camera settings.txt", "Equipment checklist.txt", "Contact sheet.pdf",
                "Lighting layout.pdf", "Photo index.csv", "Print sizes.csv", "Session notes.txt");
        addFolder(files, "Hobbies/Music",
                "Practice log.csv", "Set list.txt", "Practice schedule.pdf", "Chord chart.pdf",
                "Tempo notes.txt", "Recording checklist.txt", "Track list.csv", "Rehearsal notes.txt");
        addFolder(files, "Hobbies/Drawing",
                "Sketch index.csv", "Color chart.pdf", "Paper samples.pdf", "Pencil inventory.csv",
                "Sketchbook notes.txt", "Grid template.pdf", "Practice log.csv", "Materials checklist.txt");
        return List.copyOf(files);
    }

    private static void addFolder(List<SampleFile> files, String folder, String... names) {
        for (String name : names) {
            files.add(new SampleFile(folder, name));
        }
    }
}
