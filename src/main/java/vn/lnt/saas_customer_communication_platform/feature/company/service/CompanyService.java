package vn.lnt.saas_customer_communication_platform.feature.company.service;

import vn.lnt.saas_customer_communication_platform.feature.company.dto.AddMemberRequest;
import vn.lnt.saas_customer_communication_platform.feature.company.dto.CompanyMemberResponse;
import vn.lnt.saas_customer_communication_platform.feature.company.dto.CompanyResponse;
import vn.lnt.saas_customer_communication_platform.feature.company.dto.CreateCompanyRequest;
import vn.lnt.saas_customer_communication_platform.feature.company.dto.CreateMemberAccountRequest;
import vn.lnt.saas_customer_communication_platform.feature.company.dto.UpdateCompanyRequest;
import vn.lnt.saas_customer_communication_platform.feature.company.dto.UpdateMemberStatusRequest;

import java.util.List;

public interface CompanyService {

    CompanyResponse createCompany(String currentUserEmail, CreateCompanyRequest request);

    List<CompanyResponse> getMyCompanies(String currentUserEmail);

    CompanyResponse getCurrentCompany(String currentUserEmail);

    CompanyResponse updateCurrentCompany(String currentUserEmail, UpdateCompanyRequest request);

    CompanyResponse switchCompany(String currentUserEmail, Long companyId);

    List<CompanyMemberResponse> getCompanyMembers(String currentUserEmail);

    CompanyMemberResponse addMember(String currentUserEmail, AddMemberRequest request);

    void removeMember(String currentUserEmail, Long memberUserId);

    CompanyMemberResponse updateMemberStatus(String currentUserEmail, Long memberUserId, UpdateMemberStatusRequest request);

    CompanyMemberResponse createMemberAccount(String currentUserEmail, CreateMemberAccountRequest request);

    CompanyResponse acceptInvitationByToken(String token);

    void rejectInvitationByToken(String token);
}
