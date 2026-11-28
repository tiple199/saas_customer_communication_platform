package vn.lnt.saas_customer_communication_platform.feature.company.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.lnt.saas_customer_communication_platform.feature.company.entity.CompanyMember;
import vn.lnt.saas_customer_communication_platform.feature.company.entity.CompanyMemberId;
import vn.lnt.saas_customer_communication_platform.feature.company.entity.CompanyMemberRole;
import vn.lnt.saas_customer_communication_platform.feature.company.entity.CompanyMemberStatus;

import java.util.List;
import java.util.Optional;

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
}
