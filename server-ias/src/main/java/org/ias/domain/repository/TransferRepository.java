package org.ias.domain.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.ias.domain.entity.Transfer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TransferRepository extends JpaRepository<Transfer, Long> {

    @Query("""
            select coalesce(sum(t.amount), 0) from Transfer t
            where t.sourceAccount = :account and t.transferDate >= :from and t.transferDate < :to
            """)
    long sumAmountBetween(@Param("account") String account, @Param("from") Instant from, @Param("to") Instant to);

    Optional<Transfer> findBySourceAccountAndIdempotencyKey(String sourceAccount, String idempotencyKey);

    // Each side reads its own index already sorted and only up to the requested window; the outer query merges them.
    // A single "source = :account or destination = :account" forces a full scan and sort of the account's rows.
    @Query(nativeQuery = true, value = """
            select * from (
                (select * from transfers.transfer where source_account = :account
                 order by transfer_date desc, id desc limit :window)
                union all
                (select * from transfers.transfer where destination_account = :account
                 order by transfer_date desc, id desc limit :window)
            ) history
            order by transfer_date desc, id desc
            limit :size offset :offset
            """)
    List<Transfer> findHistory(@Param("account") String account, @Param("window") int window,
                               @Param("size") int size, @Param("offset") int offset);
}
