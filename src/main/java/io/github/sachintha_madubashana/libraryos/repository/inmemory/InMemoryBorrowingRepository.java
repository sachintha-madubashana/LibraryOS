package io.github.sachintha_madubashana.libraryos.repository.inmemory;

import io.github.sachintha_madubashana.libraryos.model.BorrowStatus;
import io.github.sachintha_madubashana.libraryos.model.BorrowingRecord;
import io.github.sachintha_madubashana.libraryos.repository.BorrowingRepository;
import io.github.sachintha_madubashana.libraryos.service.SampleData;

import java.util.*;
import java.util.stream.Collectors;

public class InMemoryBorrowingRepository implements BorrowingRepository {
    private final List<BorrowingRecord> borrowings;

    public InMemoryBorrowingRepository() {
        this.borrowings = new ArrayList<>(SampleData.getBorrowingRecords());
    }

    @Override
    public Optional<BorrowingRecord> findById(String id) {
        if (id == null || id.isBlank()) {
            return Optional.empty();
        }

        return borrowings.stream()
                .filter(borrowing -> borrowing.getRecordId().equals(id))
                .findFirst();
    }

    @Override
    public boolean existsById(String id) {
        return findById(id).isPresent();
    }

    @Override
    public List<BorrowingRecord> find(List<String> terms, List<BorrowStatus> statuses, int page, int pageSize) {
        if (pageSize <= 0) {
            throw new IllegalArgumentException("Page size must be greater than 0");
        }

        if (terms == null || statuses == null) return List.of();

        List<BorrowingRecord> matchingRecords = findMatching(terms, statuses);
        if (page <= 0) return List.copyOf(matchingRecords);

        long fromIndex = (long) (page - 1) * pageSize;
        if (fromIndex >= matchingRecords.size()) return List.of();

        int start = (int) fromIndex;
        int end = Math.min(start + pageSize, matchingRecords.size());
        return List.copyOf(matchingRecords.subList(start, end));
    }

    @Override
    public long count(List<String> terms, List<BorrowStatus> statuses) {
        if (terms == null || statuses == null) return 0;
        return findMatching(terms, statuses).size();
    }

    private List<BorrowingRecord> findMatching(List<String> terms, List<BorrowStatus> statuses) {
        List<String> cleanTerms = terms.stream()
                .filter(term -> term != null && !term.isBlank())
                .map(term -> term.toLowerCase(Locale.ROOT))
                .toList();
        List<BorrowStatus> cleanStatuses = statuses.stream()
                .filter(Objects::nonNull)
                .toList();
        boolean filterByStatus = !cleanStatuses.isEmpty() && !cleanStatuses.contains(BorrowStatus.ALL);

        return borrowings.stream()
                .filter(borrowing -> !filterByStatus || cleanStatuses.contains(borrowing.getStatus()))
                .filter(borrowing -> cleanTerms.stream().allMatch(term ->
                        (borrowing.getRecordId() != null && borrowing.getRecordId().toLowerCase(Locale.ROOT).contains(term)) ||
                        (borrowing.getMember() != null && borrowing.getMember().getFullName() != null && borrowing.getMember().getFullName().toLowerCase(Locale.ROOT).contains(term)) ||
                        (borrowing.getBook() != null && borrowing.getBook().getTitle() != null && borrowing.getBook().getTitle().toLowerCase(Locale.ROOT).contains(term))
                ))
                .toList();
    }

    @Override
    public BorrowingRecord findLast() {
        return borrowings.isEmpty() ? null : borrowings.getLast();
    }

    @Override
    public boolean save(BorrowingRecord borrowingRecord) {
        if (borrowingRecord == null || existsById(borrowingRecord.getRecordId())) {
            return false;
        }

        borrowings.add(borrowingRecord);
        return true;
    }

    @Override
    public boolean update(BorrowingRecord borrowingRecord) {
        if (borrowingRecord == null || borrowingRecord.getRecordId() == null) {
            return false;
        }

        for (int i = 0; i < borrowings.size(); i++) {
            if (borrowings.get(i).getRecordId().equals(borrowingRecord.getRecordId())) {
                borrowings.set(i, borrowingRecord);
                return true;
            }
        }

        return false;
    }

    @Override
    public boolean deleteById(String id) {
        if (id == null) {
            return false;
        }

        return borrowings.removeIf(borrowing -> borrowing.getRecordId().equals(id));
    }

    @Override
    public Map<BorrowStatus, Long> countByStatuses(List<BorrowStatus> statuses) {
        if (statuses == null) return new EnumMap<>(BorrowStatus.class);

        return borrowings.stream()
                .filter(borrowingRecord -> statuses.contains(borrowingRecord.getStatus()))
                .collect(Collectors.groupingBy(BorrowingRecord::getStatus, Collectors.counting()));
    }

}
