package org.ias.domain.repository;

import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import org.ias.domain.entity.Account;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AccountRepository extends JpaRepository<Account, String> {

    // Rows are locked in ascending account order so that opposite transfers (A->B and B->A) cannot deadlock.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Account a where a.number in :numbers order by a.number")
    List<Account> lockAllByNumber(@Param("numbers") Collection<String> numbers);
}
