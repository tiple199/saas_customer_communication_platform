package vn.lnt.saas_customer_communication_platform.feature.company.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.lnt.saas_customer_communication_platform.feature.company.entity.Company;
import vn.lnt.saas_customer_communication_platform.feature.company.entity.CompanyStatus;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface CompanyRepository extends JpaRepository<Company, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM Company c WHERE c.id = :id")
    Optional<Company> findByIdForUpdate(@Param("id") Long id);

    @Query("SELECT COUNT(c) FROM Company c WHERE c.createdAt >= :since")
    long countNewCompaniesSince(@Param("since") LocalDateTime since);

    @Query("SELECT c FROM Company c WHERE c.createdAt >= :since ORDER BY c.createdAt ASC")
    List<Company> findCompaniesCreatedSince(@Param("since") LocalDateTime since);

    @Query("SELECT c FROM Company c ORDER BY c.createdAt DESC")
    List<Company> findTopRecentCompanies(Pageable pageable);

    @Query("SELECT c FROM Company c WHERE " +
           "(:keyword IS NULL OR LOWER(c.name) LIKE LOWER(CONCAT('%', :keyword, '%'))) AND " +
           "(:status IS NULL OR c.status = :status)")
    Page<Company> searchCompanies(@Param("keyword") String keyword, @Param("status") CompanyStatus status, Pageable pageable);
}
