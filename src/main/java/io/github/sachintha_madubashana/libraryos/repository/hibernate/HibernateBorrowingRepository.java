package io.github.sachintha_madubashana.libraryos.repository.hibernate;

import io.github.sachintha_madubashana.libraryos.database.HibernateSessionFactory;
import io.github.sachintha_madubashana.libraryos.database.entity.BookEntity;
import io.github.sachintha_madubashana.libraryos.database.entity.BorrowingRecordEntity;
import io.github.sachintha_madubashana.libraryos.database.entity.BorrowingStatusEntity;
import io.github.sachintha_madubashana.libraryos.database.entity.MemberEntity;
import io.github.sachintha_madubashana.libraryos.model.*;
import io.github.sachintha_madubashana.libraryos.repository.BorrowingRepository;
import org.hibernate.Session;
import org.hibernate.Transaction;
import org.hibernate.query.Query;

import java.util.*;

public class HibernateBorrowingRepository implements BorrowingRepository {

    private static final String FIND_BY_RECORD_ID_QUERY =
            "FROM BorrowingRecordEntity WHERE recordId = :code";

    @Override
    public Optional<BorrowingRecord> findById(String code) {
        if (code == null || code.isEmpty()) return Optional.empty();

        try (Session session = HibernateSessionFactory.getSessionFactory().openSession()) {
            BorrowingRecordEntity entity = session.createQuery(FIND_BY_RECORD_ID_QUERY, BorrowingRecordEntity.class)
                    .setParameter("code", code)
                    .uniqueResult();
            if (entity != null) return Optional.of(toDto(entity));
            return Optional.empty();
        }
    }

    @Override
    public boolean existsById(String code) {
        return findById(code).isPresent();
    }

    @Override
    public List<BorrowingRecord> find(List<String> terms, List<BorrowStatus> statuses, int page, int pageSize) {
        if (pageSize <= 0) {
            throw new IllegalArgumentException("Page size must be greater than 0");
        }

        if (terms == null || statuses == null) return new ArrayList<>();

        StringBuilder query = new StringBuilder("FROM BorrowingRecordEntity WHERE 1=1");
        Map<String, Object> params = appendFilters(query, terms, statuses);

        query.append(" ORDER BY recordId DESC");

        return getBorrowingRecords(query, params, page, pageSize);
    }

    @Override
    public long count(List<String> terms, List<BorrowStatus> statuses) {
        if (terms == null || statuses == null) return 0;

        StringBuilder query = new StringBuilder("SELECT COUNT(*) FROM BorrowingRecordEntity WHERE 1=1");
        Map<String, Object> params = appendFilters(query, terms, statuses);

        try (Session session = HibernateSessionFactory.getSessionFactory().openSession()) {
            Query<Long> sessionQuery = session.createQuery(query.toString(), Long.class);
            params.forEach(sessionQuery::setParameter);
            return sessionQuery.getSingleResult();
        }
    }

    @Override
    public BorrowingRecord findLast() {
        try (Session session = HibernateSessionFactory.getSessionFactory().openSession()) {
            BorrowingRecordEntity entity = session
                    .createQuery("FROM BorrowingRecordEntity ORDER BY recordId DESC", BorrowingRecordEntity.class)
                    .setMaxResults(1)
                    .uniqueResult();
            if (entity != null) return toDto(entity);
            return null;
        }
    }

    @Override
    public boolean save(BorrowingRecord borrowingRecord) {
        if (borrowingRecord == null || existsById(borrowingRecord.getRecordId())) {
            return false;
        }

        Transaction transaction = null;
        try (Session session = HibernateSessionFactory.getSessionFactory().openSession()) {

            MemberEntity memberEntity = session.find(MemberEntity.class, borrowingRecord.getMember().getId());
            if (memberEntity == null) return false;

            BookEntity bookEntity = session.find(BookEntity.class, borrowingRecord.getBook().getId());
            if (bookEntity == null) return false;

            BorrowingStatusEntity statusEntity = BorrowingStatusEntity.fromBorrowStatus(borrowingRecord.getStatus());
            statusEntity = session.merge(statusEntity);

            BorrowingRecordEntity entity = new BorrowingRecordEntity();
            entity.setRecordId(borrowingRecord.getRecordId());
            entity.setMember(memberEntity);
            entity.setBook(bookEntity);
            entity.setIssueDate(borrowingRecord.getIssueDate());
            entity.setDueDate(borrowingRecord.getDueDate());
            entity.setReturnDate(borrowingRecord.getReturnDate());
            entity.setStatus(statusEntity);

            transaction = session.beginTransaction();
            session.persist(entity);
            transaction.commit();
            return true;
        } catch (Exception e) {
            if (transaction != null && transaction.isActive()) transaction.rollback();
            throw new RuntimeException("Failed to save borrowing record.", e);
        }
    }

    @Override
    public boolean update(BorrowingRecord borrowingRecord) {
        if (borrowingRecord == null || borrowingRecord.getRecordId() == null) return false;

        Transaction transaction = null;
        try (Session session = HibernateSessionFactory.getSessionFactory().openSession()) {
            BorrowingRecordEntity entity = session
                    .createQuery(FIND_BY_RECORD_ID_QUERY, BorrowingRecordEntity.class)
                    .setParameter("code", borrowingRecord.getRecordId())
                    .uniqueResult();
            if (entity == null) return false;

            MemberEntity memberEntity = session.find(MemberEntity.class, borrowingRecord.getMember().getId());
            BookEntity bookEntity = session.find(BookEntity.class, borrowingRecord.getBook().getId());
            BorrowingStatusEntity statusEntity = BorrowingStatusEntity.fromBorrowStatus(borrowingRecord.getStatus());
            statusEntity = session.merge(statusEntity);

            entity.setMember(memberEntity);
            entity.setBook(bookEntity);
            entity.setIssueDate(borrowingRecord.getIssueDate());
            entity.setDueDate(borrowingRecord.getDueDate());
            entity.setReturnDate(borrowingRecord.getReturnDate());
            entity.setStatus(statusEntity);

            transaction = session.beginTransaction();
            session.merge(entity);
            transaction.commit();
            return true;
        } catch (Exception e) {
            if (transaction != null && transaction.isActive()) transaction.rollback();
            throw new RuntimeException("Failed to update borrowing record.", e);
        }
    }

    @Override
    public boolean deleteById(String code) {
        if (code == null || !existsById(code)) return false;

        Transaction transaction = null;
        try (Session session = HibernateSessionFactory.getSessionFactory().openSession()) {

            BorrowingRecordEntity entity = session
                    .createQuery(FIND_BY_RECORD_ID_QUERY, BorrowingRecordEntity.class)
                    .setParameter("code", code)
                    .uniqueResult();

            if (entity == null) return false;

            transaction = session.beginTransaction();
            session.remove(entity);
            transaction.commit();
            return true;
        } catch (Exception e) {
            if (transaction != null && transaction.isActive()) transaction.rollback();
            throw new RuntimeException("Failed to delete borrowing record.", e);
        }
    }

    private Map<String, Object> appendStatuesToQuery(List<BorrowStatus> statuses, StringBuilder query) {
        Map<String, Object> params = new HashMap<>();
        boolean isFirst = true;

        for (BorrowStatus status : statuses) {
            if (status == null) continue;

            if (isFirst) {
                query.append(" AND (status.id = :").append(status.name());
                isFirst = false;
            } else {
                query.append(" OR status.id = :").append(status.name());
            }
            params.put(status.name(), status.getValue());
        }
        query.append(")");
        return params;
    }

    private Map<String, Object> appendFilters(StringBuilder query, List<String> terms, List<BorrowStatus> statuses) {
        Map<String, Object> params = new HashMap<>();

        for (int idx = 0; idx < terms.size(); idx++) {
            if (terms.get(idx) == null || terms.get(idx).isBlank()) continue;
            String paramKey = "t" + idx;
            query.append(" AND (LOWER(recordId) LIKE :").append(paramKey);
            query.append(" OR LOWER(member.fullName) LIKE :").append(paramKey).append("_name");
            query.append(" OR LOWER(book.title) LIKE :").append(paramKey).append("_title)");
            String likeValue = "%" + terms.get(idx).toLowerCase(Locale.ROOT) + "%";
            params.put(paramKey, likeValue);
            params.put(paramKey + "_name", likeValue);
            params.put(paramKey + "_title", likeValue);
        }

        if (!statuses.isEmpty() && !statuses.contains(BorrowStatus.ALL)) {
            List<BorrowStatus> nonNullStatuses = statuses.stream().filter(Objects::nonNull).toList();
            if (!nonNullStatuses.isEmpty()) {
                params.putAll(appendStatuesToQuery(nonNullStatuses, query));
            }
        }

        return params;
    }

    @Override
    public Map<BorrowStatus, Long> countByStatuses(List<BorrowStatus> statuses) {
        Map<BorrowStatus, Long> counts = new EnumMap<>(BorrowStatus.class);
        if (statuses == null || statuses.isEmpty()) {
            return counts;
        }

        StringBuilder query = new StringBuilder("SELECT status.id, COUNT(*) FROM BorrowingRecordEntity WHERE 1=1");
        Map<String, Object> params = appendStatuesToQuery(statuses, query);
        query.append(" GROUP BY status.id");

        try (Session session = HibernateSessionFactory.getSessionFactory().openSession()) {
            Query<Object[]> sessionQuery = session.createQuery(query.toString(), Object[].class);
            params.forEach(sessionQuery::setParameter);

            List<Object[]> result = sessionQuery.getResultList();

            for (var row : result) {
                Integer statusId = (Integer) row[0];
                Long count = (Long) row[1];
                counts.put(BorrowStatus.fromValue(statusId), count);
            }
            return counts;
        }
    }

    private List<BorrowingRecord> getBorrowingRecords(StringBuilder query, Map<String, Object> params, int page, int pageSize) {
        List<BorrowingRecord> records = new ArrayList<>();
        try (Session session = HibernateSessionFactory.getSessionFactory().openSession()) {
            Query<BorrowingRecordEntity> sessionQuery = session.createQuery(query.toString(), BorrowingRecordEntity.class);
            params.forEach(sessionQuery::setParameter);
            if (page > 0) {
                long firstResult = (long) (page - 1) * pageSize;
                if (firstResult > Integer.MAX_VALUE) return records;
                sessionQuery.setFirstResult((int) firstResult);
                sessionQuery.setMaxResults(pageSize);
            }
            List<BorrowingRecordEntity> entities = sessionQuery.getResultList();
            for (BorrowingRecordEntity entity : entities) {
                records.add(toDto(entity));
            }
            return records;
        }
    }

    private BorrowingRecord toDto(BorrowingRecordEntity entity) {
        Category category = new Category(
                entity.getBook().getCategory().getId(),
                entity.getBook().getCategory().getName()
        );

        Book book = new Book(
                entity.getBook().getId(),
                entity.getBook().getCode(),
                entity.getBook().getTitle(),
                entity.getBook().getAuthor(),
                entity.getBook().getPublishedYear(),
                category,
                entity.getBook().getTotalCopies(),
                entity.getBook().getAvailableCopies()
        );

        Member member = new Member(
                entity.getMember().getId(),
                entity.getMember().getCode(),
                entity.getMember().getFullName(),
                entity.getMember().getEmail(),
                entity.getMember().getPhone(),
                entity.getMember().getAddress(),
                entity.getMember().getJoinedDate()
        );

        BorrowStatus status = entity.getStatus().toBorrowStatus();

        return new BorrowingRecord(
                entity.getRecordId(),
                member,
                book,
                entity.getIssueDate(),
                entity.getDueDate(),
                entity.getReturnDate(),
                status
        );
    }
}
