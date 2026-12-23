package vn.lnt.saas_customer_communication_platform.feature.company.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.lnt.saas_customer_communication_platform.feature.company.entity.CompanyMember;
import vn.lnt.saas_customer_communication_platform.feature.company.entity.CompanyMemberId;
import vn.lnt.saas_customer_communication_platform.feature.company.entity.CompanyMemberRole;
import vn.lnt.saas_customer_communication_platform.feature.company.entity.CompanyMemberStatus;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface CompanyMemberRepository extends JpaRepository<CompanyMember, CompanyMemberId> {

    List<CompanyMember> findByIdUserId(Long userId);

    List<CompanyMember> findByIdUserIdAndStatus(Long userId, CompanyMemberStatus status);

    List<CompanyMember> findByIdCompanyId(Long companyId);

    Optional<CompanyMember> findByIdUserIdAndIdCompanyId(Long userId, Long companyId);

    boolean existsByIdUserIdAndIdCompanyId(Long userId, Long companyId);

    boolean existsByIdUserIdAndIdCompanyIdAndStatus(Long userId, Long companyId, CompanyMemberStatus status);

    long countByIdCompanyIdAndStatus(Long companyId, CompanyMemberStatus status);

    Optional<CompanyMember> findByIdCompanyIdAndRole(Long companyId, CompanyMemberRole role);

    Optional<CompanyMember> findByInvitationToken(String invitationToken);

    @Query("SELECT cm.id.userId FROM CompanyMember cm WHERE cm.id.companyId = :companyId AND cm.status = :status AND cm.id.userId IN :userIds")
    Set<Long> findUserIdsByCompanyIdAndStatusAndUserIdIn(@Param("companyId") Long companyId,
                                                         @Param("status") CompanyMemberStatus status,
                                                         @Param("userIds") Collection<Long> userIds);
}
