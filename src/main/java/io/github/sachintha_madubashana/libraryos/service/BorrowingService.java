package io.github.sachintha_madubashana.libraryos.service;

import io.github.sachintha_madubashana.libraryos.common.result.Result;
import io.github.sachintha_madubashana.libraryos.model.BorrowStatus;
import io.github.sachintha_madubashana.libraryos.model.BorrowingRecord;
import io.github.sachintha_madubashana.libraryos.repository.BorrowingRepository;

import java.util.List;

public class BorrowingService {
    private final BorrowingRepository borrowingRepository;

    public BorrowingService(BorrowingRepository borrowingRepository) {
        this.borrowingRepository = borrowingRepository;
    }

    public Result<BorrowingRecord> addBorrowing(BorrowingRecord borrowingRecord) {
        if (borrowingRecord == null) {
            return Result.error(
                    "Invalid borrowing record",
                    "Borrowing information is required."
            );
        }

        if (borrowingRepository.existsById(borrowingRecord.getRecordId())) {
            return Result.error(
                    "Duplicate borrowing record ID",
                    "A borrowing record with this ID already exists."
            );
        }

        boolean isSaved = borrowingRepository.save(borrowingRecord);

        if (!isSaved) {
            return Result.error(
                    "Unable to add borrowing record",
                    "The borrowing record could not be saved."
            );
        }

        return Result.success(
                "Borrowing record added successfully",
                "The new borrowing record has been added.",
                borrowingRecord
        );
    }

    public Result<List<BorrowingRecord>> getBorrowings(int page, int pageSize) {
        return getBorrowings(List.of(), List.of(), page, pageSize);
    }

    public Result<List<BorrowingRecord>> getBorrowings(List<String> terms, List<BorrowStatus> statuses, int page, int pageSize) {
        if (pageSize <= 0) {
            throw new IllegalArgumentException("Page size must be greater than 0");
        }

        List<BorrowingRecord> borrowingsList = borrowingRepository.find(terms, statuses, page, pageSize);

        if (borrowingsList == null) {
            return Result.error(
                    "Unable to retrieve Borrowings",
                    "The Borrowing list could not be loaded."
            );
        }

        return Result.success(
                "Borrowings retrieved successfully",
                "The borrowing list has been loaded.",
                borrowingsList
        );
    }

    public int getBorrowingPageCount(List<String> terms, List<BorrowStatus> statuses, int pageSize) {
        long count = borrowingRepository.count(terms, statuses);
        long pages = Math.ceilDiv(count, pageSize);
        return (int) Math.min(Integer.MAX_VALUE, pages);
    }

    public Result<BorrowingRecord> updateBorrowing(BorrowingRecord borrowing) {
        if (borrowing == null) {
            return Result.error(
                    "Invalid borrowing",
                    "Borrowing information is required."
            );
        }

        if (!borrowingRepository.existsById(borrowing.getRecordId())) {
            return Result.error(
                    "Borrowing not found",
                    "The borrowing with the provided ID does not exist."
            );
        }

        boolean isUpdated = borrowingRepository.update(borrowing);

        if (!isUpdated) {
            return Result.error(
                    "Unable to update borrowing",
                    "The borrowing could not be isUpdated."
            );
        }

        return Result.success(
                "Borrowing updated successfully",
                "The borrowing has been updated.",
                borrowing
        );
    }

    public Result<String> generateBorrowingId() {
        BorrowingRecord lastBorrowingRecord = borrowingRepository.findLast();
        String newRecordId = getNewBorrowingId(0);

        if (!lastBorrowingRecord.getRecordId().isEmpty()) {
            int recordCount = Integer.parseInt(lastBorrowingRecord.getRecordId().substring(2));
            newRecordId = getNewBorrowingId(recordCount);
        }

        return Result.success(
                "Borrowing id generated successfully",
                "The borrowing id has been generated.",
                newRecordId
        );
    }

    private String getNewBorrowingId(int number) {
        return "br" + String.format("%06d", (number + 1));
    }

    public Result<List<BorrowingRecord>> findActiveLoans() {
        List<BorrowingRecord> activities = borrowingRepository.find(List.of(), List.of(BorrowStatus.BORROWED, BorrowStatus.OVERDUE),0, Integer.MAX_VALUE);

        if (activities == null) {
            return Result.error(
                    "Unable to retrieve Borrowing Records",
                    "The Borrowing Record list could not be loaded."
            );
        }

        return Result.success(
                "Borrowing Records retrieved successfully",
                "The Borrowing Record list has been loaded.",
                activities
        );
    }

    public Result<List<BorrowingRecord>> filterLoans(BorrowStatus status, int page, int pageSize) {
        if (pageSize <= 0) {
            return Result.error(
                    "Invalid page size",
                    "The page size must be greater than zero."
            );
        }
        List<BorrowingRecord> activities = borrowingRepository.find(List.of(), List.of(status),page, pageSize);

        if (activities == null) {
            return Result.error(
                    "Unable to retrieve Borrowing Records",
                    "The Borrowing Record list could not be loaded."
            );
        }

        return Result.success(
                "Borrowing Records retrieved successfully",
                "The Borrowing Record list has been loaded.",
                activities
        );
    }

    public Result<List<BorrowingRecord>> searchBorrowings(String query, List<BorrowStatus> status) {
        if (query == null || query.isBlank()) {
            return Result.error(
                    "Empty search query",
                    "The search query cannot be empty."
            );
        }

        String[] terms = query.trim().toLowerCase().split("[\\s-]+");
        List<BorrowingRecord> results = borrowingRepository.find(List.of(terms), status, 0, Integer.MAX_VALUE);

        if (results == null) {
            return Result.error(
                    "Unable to retrieve Borrowing Records",
                    "The Borrowing Record list could not be loaded."
            );
        }

        return Result.success(
                "Search complete",
                "The search has been completed.",
                results
        );
    }
}
