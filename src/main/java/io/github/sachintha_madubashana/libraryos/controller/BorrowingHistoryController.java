package io.github.sachintha_madubashana.libraryos.controller;

import io.github.sachintha_madubashana.libraryos.controller.component.AutocompletePopup;
import io.github.sachintha_madubashana.libraryos.controller.component.InputField;
import io.github.sachintha_madubashana.libraryos.controller.component.Pagination;
import io.github.sachintha_madubashana.libraryos.controller.component.table.DataColumn;
import io.github.sachintha_madubashana.libraryos.controller.component.table.DataTable;
import io.github.sachintha_madubashana.libraryos.event.NotificationEvent;
import io.github.sachintha_madubashana.libraryos.model.*;
import io.github.sachintha_madubashana.libraryos.service.AppServices;
import io.github.sachintha_madubashana.libraryos.service.BorrowingService;
import javafx.beans.binding.Bindings;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.function.Function;

public class BorrowingHistoryController {

    @FXML
    VBox root;

    @FXML
    Button allBtn;

    @FXML
    Button borrowed;

    @FXML
    Button returnedBtn;

    @FXML
    Button overDueBtn;

    @FXML
    Button searchBtn;

    @FXML
    InputField searchInput;

    ObservableList<BorrowingRecord> borrowings;

    AutocompletePopup<BorrowingRecord> popup;

    List<BorrowingRecord> filtered;

    BorrowStatus currentFilterStatus = BorrowStatus.ALL;
    private List<String> searchTerms = List.of();
    private Pagination pagination;
    private static final int PAGE_SIZE = 10;

    @FXML
    private void initialize() {
        borrowings = FXCollections.observableArrayList();
        initiateButtonActions();

        filterBorrowings(1);
        generateTable();

        popup = new AutocompletePopup<>();
        initListener();
    }

    private void initListener() {
        searchInput.setOnInputChange((obs, oldValue, newValue) -> {
            search(newValue);
        });
        searchInput.setOnKeyPressed(event -> {
            if (event.getCode() == KeyCode.ENTER) {
                showSearchedResult(null);
            }
        });
        popup.setOnSuggestionSelected(selectedStudent -> {
            searchInput.setInputValue(selectedStudent.toString());
            showSearchedResult(selectedStudent);
        });
        searchInput.focusedProperty().addListener((observable, oldValue, isFocused) -> {
            if (Boolean.TRUE.equals(isFocused) && filtered != null && !filtered.isEmpty() && !popup.isShowing() && !searchInput.getInputValue().isBlank()) {
                popup.showBelow(searchInput);
            }
        });
    }

    private void initiateButtonActions() {
        allBtn.setOnAction(_ -> {
            currentFilterStatus = BorrowStatus.ALL;
            filterBorrowings(1);
        });

        borrowed.setOnAction(_ -> {
            currentFilterStatus = BorrowStatus.BORROWED;
            filterBorrowings(1);
        });

        returnedBtn.setOnAction(_ -> {
            currentFilterStatus = BorrowStatus.RETURNED;
            filterBorrowings(1);
        });

        overDueBtn.setOnAction(_ -> {
            currentFilterStatus = BorrowStatus.OVERDUE;
            filterBorrowings(1);
        });

        searchBtn.setOnAction(_ -> {
            showSearchedResult(null);
        });
    }

    private void generateTable() {
        DataTable<BorrowingRecord> table = new DataTable<>();
        table.setMinHeight(360);

        table.addColumns(
                DataColumn.of("RECORD ID", ((Function<BorrowingRecord, String>) BorrowingRecord::getRecordId).andThen(String::toUpperCase)).width(100),
                DataColumn.of("MEMBER", (((Function<BorrowingRecord, Member>) BorrowingRecord::getMember).andThen(Member::getFullName))).width(170),
                DataColumn.of("BOOK TITLE", (((Function<BorrowingRecord, Book>) BorrowingRecord::getBook).andThen(Book::getTitle))).width(240),
                DataColumn.of("ISSUE DATE", BorrowingRecord::getIssueDate).width(120),
                DataColumn.of("DUE DATE", BorrowingRecord::getDueDate).width(120),
                DataColumn.of("RETURN DATE", BorrowingRecord::getReturnDate).width(120),
                DataColumn.of("STATUS", BorrowingRecord::getStatus).width(110)
        );

        table.setItems(borrowings);

        pagination = new Pagination(getBorrowingHistoryService().getBorrowingPageCount(searchTerms, getSelectedStatuses(), PAGE_SIZE));

        pagination.currentPageProperty().addListener(
                (observable, oldPage, newPage) -> {
                    int page = newPage.intValue();
                    filterBorrowings(page);
                }
        );

        Label paginationLabel = new Label();
        paginationLabel.textProperty().bind(Bindings.size(borrowings).asString(" %d records shown"));
        paginationLabel.getStyleClass().add("text-caption");
        paginationLabel.setAlignment(Pos.CENTER_LEFT);
        paginationLabel.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(paginationLabel, Priority.ALWAYS);

        HBox paginationContainer = new HBox();
        paginationContainer.setAlignment(Pos.CENTER);
        paginationContainer.getChildren().addAll(paginationLabel, pagination);

        table.setMaxHeight(Double.MAX_VALUE);
        VBox.setVgrow(table, Priority.ALWAYS);

        root.getChildren().addAll(table, paginationContainer);
    }

    private void search(String value) {
        if (value == null || value.isBlank()) {
            searchTerms = List.of();
            filterBorrowings(1);
            popup.hide();
            return;
        }

        filtered = AppServices.getInstance().getBorrowingHistoryService().searchBorrowings(value, List.of(currentFilterStatus)).getData();
        popup.setSuggestions(filtered);

        if (!filtered.isEmpty()) {
            popup.showBelow(searchInput);
        } else {
            popup.hide();
        }
    }

    private void showSearchedResult(BorrowingRecord borrowRecord) {
        String value = searchInput.getInputValue();
        if (value.isBlank()) {
            root.fireEvent(new NotificationEvent(new Notification("Empty search query", "The search query cannot be empty.", Notification.Type.ALERT_WARNING)));
            return;
        }

        if (borrowRecord != null) {
            borrowings.setAll(borrowRecord);
        }

        if (filtered == null || filtered.isEmpty()) {
            root.fireEvent(new NotificationEvent(new Notification("No results found", "No borrowing records found for the search term: " + value, Notification.Type.ALERT_INFO)));
            return;
        }

        searchTerms = borrowRecord == null
                ? List.of(value.trim().toLowerCase().split("[\\s-]+"))
                : List.of(borrowRecord.getRecordId().toLowerCase());
        filterBorrowings(1);
    }

    private void filterBorrowings(int page) {
        buttonSelectorByStatus(currentFilterStatus);
        var service = getBorrowingHistoryService();
        List<BorrowStatus> statuses = getSelectedStatuses();

        if (pagination != null) {
            int pageCount = service.getBorrowingPageCount(searchTerms, statuses, PAGE_SIZE);
            page = Math.clamp(page, 1, pageCount);
            pagination.setPageCount(pageCount);
            if (pagination.getCurrentPage() != page) {
                pagination.setCurrentPage(page);
            }
        }

        borrowings.setAll(service.getBorrowings(searchTerms, statuses, page, PAGE_SIZE).getData());
    }

    private List<BorrowStatus> getSelectedStatuses() {
        return currentFilterStatus == BorrowStatus.ALL ? List.of() : List.of(currentFilterStatus);
    }

    private BorrowingService getBorrowingHistoryService() {
        return AppServices.getInstance().getBorrowingHistoryService();
    }

    private void buttonSelectorByStatus(BorrowStatus status) {
        if (filtered != null) {
            filtered.clear();
        }
        resetButtonStyles(allBtn, borrowed, returnedBtn, overDueBtn);
        switch (status) {
            case BORROWED -> selectButton(borrowed);
            case RETURNED -> selectButton(returnedBtn);
            case OVERDUE -> selectButton(overDueBtn);
            default -> selectButton(allBtn);
        }
    }

    private void resetButtonStyles(Button... buttons) {
        for (Button button : buttons) {
            deselectButton(button);
        }
    }

    private void selectButton(Button button) {
        button.getStyleClass().clear();
        button.getStyleClass().addAll("button", "button-primary");
    }

    private void deselectButton(Button button) {
        button.getStyleClass().clear();
        button.getStyleClass().addAll("button", "button-secondary");
    }
}
