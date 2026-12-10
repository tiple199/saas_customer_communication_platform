package vn.lnt.saas_customer_communication_platform.feature.company.security;

import org.springframework.stereotype.Component;
import vn.lnt.saas_customer_communication_platform.feature.company.entity.Company;
import vn.lnt.saas_customer_communication_platform.feature.company.entity.CompanyMemberRole;
import vn.lnt.saas_customer_communication_platform.feature.company.entity.CompanyMemberStatus;
import vn.lnt.saas_customer_communication_platform.feature.company.entity.CompanyStatus;
import vn.lnt.saas_customer_communication_platform.feature.company.repository.CompanyMemberRepository;
import vn.lnt.saas_customer_communication_platform.feature.company.repository.CompanyRepository;

@Component("companySecurity")
public class CompanySecurityEvaluator {

    private final CompanyMemberRepository companyMemberRepository;
    private final CompanyRepository companyRepository;

    public CompanySecurityEvaluator(CompanyMemberRepository companyMemberRepository,
            CompanyRepository companyRepository) {
        this.companyMemberRepository = companyMemberRepository;
        this.companyRepository = companyRepository;
    }

    public CompanyStatus getCompanyStatus(Long companyId) {
        if (companyId == null) {
            return null;
        }
        return companyRepository.findById(companyId)
                .map(Company::getStatus)
                .orElse(null);
    }

    public boolean isCompanyActive(Long companyId) {
        return getCompanyStatus(companyId) == CompanyStatus.ACTIVE;
    }

    public boolean isCompanySuspended(Long companyId) {
        return getCompanyStatus(companyId) == CompanyStatus.SUSPENDED;
    }

    public boolean isActiveMember(Long userId, Long companyId) {
        if (userId == null || companyId == null) {
            return false;
        }
        return companyMemberRepository.existsByIdUserIdAndIdCompanyIdAndStatus(
                userId, companyId, CompanyMemberStatus.ACTIVE);
    }

    public boolean isMember(Long userId, Long companyId) {
        if (userId == null || companyId == null) {
            return false;
        }
        if (!isCompanyActive(companyId)) {
            return false;
        }
        return isActiveMember(userId, companyId);
    }

    public boolean isOwnerOrAdmin(Long userId, Long companyId) {
        if (userId == null || companyId == null) {
            return false;
        }
        if (!isCompanyActive(companyId)) {
            return false;
        }
        return companyMemberRepository.findByIdUserIdAndIdCompanyId(userId, companyId)
                .map(member -> member.getStatus() == CompanyMemberStatus.ACTIVE &&
                        (member.getRole() == CompanyMemberRole.OWNER || member.getRole() == CompanyMemberRole.ADMIN))
                .orElse(false);
    }
}
