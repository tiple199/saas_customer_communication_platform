package vn.lnt.saas_customer_communication_platform.feature.company.service.impl;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.lnt.saas_customer_communication_platform.config.tenant.TenantContext;
import vn.lnt.saas_customer_communication_platform.exception.DuplicateResourceException;
import vn.lnt.saas_customer_communication_platform.exception.InvalidOperationException;
import vn.lnt.saas_customer_communication_platform.exception.ResourceNotFoundException;
import vn.lnt.saas_customer_communication_platform.feature.auth.entity.User;
import vn.lnt.saas_customer_communication_platform.feature.auth.repository.UserRepository;
import vn.lnt.saas_customer_communication_platform.feature.company.dto.AddMemberRequest;
import vn.lnt.saas_customer_communication_platform.feature.company.dto.CompanyMemberResponse;
import vn.lnt.saas_customer_communication_platform.feature.company.dto.CompanyResponse;
import vn.lnt.saas_customer_communication_platform.feature.company.dto.CreateCompanyRequest;
import vn.lnt.saas_customer_communication_platform.feature.company.dto.CreateMemberAccountRequest;
import vn.lnt.saas_customer_communication_platform.feature.company.dto.UpdateCompanyRequest;
import vn.lnt.saas_customer_communication_platform.feature.company.dto.UpdateMemberStatusRequest;
import vn.lnt.saas_customer_communication_platform.feature.company.entity.Company;
import vn.lnt.saas_customer_communication_platform.feature.company.entity.CompanyMember;
import vn.lnt.saas_customer_communication_platform.feature.company.entity.CompanyMemberRole;
import vn.lnt.saas_customer_communication_platform.feature.company.entity.CompanyMemberStatus;
import vn.lnt.saas_customer_communication_platform.feature.company.repository.CompanyMemberRepository;
import vn.lnt.saas_customer_communication_platform.feature.company.repository.CompanyRepository;
import vn.lnt.saas_customer_communication_platform.feature.company.service.CompanyInvitationMailService;
import vn.lnt.saas_customer_communication_platform.feature.company.service.CompanyService;
import vn.lnt.saas_customer_communication_platform.feature.subscription.service.PlanLimitEnforcementService;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class CompanyServiceImpl implements CompanyService {

    private final CompanyRepository companyRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final PlanLimitEnforcementService planLimitEnforcementService;
    private final CompanyInvitationMailService companyInvitationMailService;

    public CompanyServiceImpl(CompanyRepository companyRepository,
            CompanyMemberRepository companyMemberRepository,
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            PlanLimitEnforcementService planLimitEnforcementService,
            CompanyInvitationMailService companyInvitationMailService) {
        this.companyRepository = companyRepository;
        this.companyMemberRepository = companyMemberRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.planLimitEnforcementService = planLimitEnforcementService;
        this.companyInvitationMailService = companyInvitationMailService;
    }

    private User getUserByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", email));
    }

    private Company getCompanyByIdOrThrow(Long companyId) {
        return companyRepository.findById(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company", "id", companyId));
    }

    private Long resolveTargetCompanyId(Long companyId) {
        Long targetCompanyId = companyId != null ? companyId : TenantContext.getTenantId();
        if (targetCompanyId == null) {
            throw new InvalidOperationException("Bạn chưa chọn công ty hoạt động");
        }
        return targetCompanyId;
    }

    private CompanyMember getActiveAdminOrOwnerMember(User currentUser, Long companyId, String actionErrorMessage) {
        CompanyMember member = companyMemberRepository.findByIdUserIdAndIdCompanyId(currentUser.getId(), companyId)
                .orElseThrow(() -> new InvalidOperationException("Bạn không phải là thành viên của công ty này"));

        if (member.getStatus() != CompanyMemberStatus.ACTIVE) {
            throw new InvalidOperationException("Tài khoản của bạn không ở trạng thái hoạt động trong công ty này");
        }

        if (member.getRole() != CompanyMemberRole.OWNER && member.getRole() != CompanyMemberRole.ADMIN) {
            throw new InvalidOperationException(actionErrorMessage);
        }

        return member;
    }

    private void validateHigherPriority(CompanyMemberRole inviterRole, CompanyMemberRole targetRole,
            String errorMessage) {
        if (inviterRole.getPriority() <= targetRole.getPriority()) {
            throw new InvalidOperationException(errorMessage);
        }
    }

    private CompanyMember saveOrReactivateMember(User targetUser, Long companyId, CompanyMemberRole role,
            CompanyMemberStatus targetStatus) {
        CompanyMember memberToSave;
        var existingMemberOpt = companyMemberRepository.findByIdUserIdAndIdCompanyId(targetUser.getId(), companyId);
        if (existingMemberOpt.isPresent()) {
            CompanyMember existingMember = existingMemberOpt.get();
            if (existingMember.getStatus() == CompanyMemberStatus.ACTIVE) {
                throw new DuplicateResourceException("CompanyMember", "email", targetUser.getEmail());
            }
            if (existingMember.getStatus() == CompanyMemberStatus.PENDING) {
                throw new InvalidOperationException("Người dùng này đã có lời mời tham gia công ty đang chờ xác nhận");
            }
            existingMember.setStatus(targetStatus);
            existingMember.setRole(role);
            memberToSave = existingMember;
        } else {
            memberToSave = new CompanyMember(
                    targetUser.getId(),
                    companyId,
                    role,
                    targetStatus);
        }

        if (targetStatus == CompanyMemberStatus.PENDING) {
            memberToSave.setInvitationToken(UUID.randomUUID().toString());
            memberToSave.setInvitationExpiresAt(LocalDateTime.now().plusHours(48));
        } else {
            memberToSave.setInvitationToken(null);
            memberToSave.setInvitationExpiresAt(null);
        }
        return companyMemberRepository.save(memberToSave);
    }

    private void updateTargetUserCompanyIfNull(User targetUser, Long companyId) {
        if (targetUser.getCurrentCompanyId() == null) {
            targetUser.setCurrentCompanyId(companyId);
            userRepository.save(targetUser);
        }
    }

    @Override
    @Transactional
    public CompanyResponse createCompany(String currentUserEmail, CreateCompanyRequest request) {
        User currentUser = getUserByEmail(currentUserEmail);

        Company company = new Company(
                request.getName(),
                null,
                "ACTIVE");
        Company savedCompany = companyRepository.save(company);

        CompanyMember member = new CompanyMember(
                currentUser.getId(),
                savedCompany.getId(),
                CompanyMemberRole.OWNER,
                CompanyMemberStatus.ACTIVE);
        CompanyMember savedMember = companyMemberRepository.save(member);

        updateTargetUserCompanyIfNull(currentUser, savedCompany.getId());

        return CompanyResponse.fromEntity(savedCompany, savedMember.getRole(), savedMember.getJoinedAt());
    }

    @Override
    @Transactional(readOnly = true)
    public List<CompanyResponse> getMyCompanies(String currentUserEmail) {
        User currentUser = getUserByEmail(currentUserEmail);

        // Chỉ trả về các công ty mà người dùng đã chấp nhận & đang ở trạng thái ACTIVE
        List<CompanyMember> memberships = companyMemberRepository.findByIdUserIdAndStatus(
                currentUser.getId(), CompanyMemberStatus.ACTIVE);
        if (memberships.isEmpty()) {
            return List.of();
        }

        List<Long> companyIds = memberships.stream()
                .map(m -> m.getId().getCompanyId())
                .collect(Collectors.toList());

        Map<Long, Company> companyMap = companyRepository.findAllById(companyIds).stream()
                .collect(Collectors.toMap(Company::getId, Function.identity()));

        return memberships.stream()
                .filter(m -> companyMap.containsKey(m.getId().getCompanyId()))
                .map(m -> {
                    Company company = companyMap.get(m.getId().getCompanyId());
                    return CompanyResponse.fromEntity(company, m.getRole(), m.getJoinedAt());
                })
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public CompanyResponse getCompanyById(String currentUserEmail, Long companyId) {
        User currentUser = getUserByEmail(currentUserEmail);
        Company company = getCompanyByIdOrThrow(companyId);

        CompanyMember member = companyMemberRepository.findByIdUserIdAndIdCompanyId(currentUser.getId(), companyId)
                .orElseThrow(() -> new InvalidOperationException("Bạn không có quyền truy cập công ty này"));

        return CompanyResponse.fromEntity(company, member.getRole(), member.getJoinedAt());
    }

    @Override
    @Transactional
    public CompanyResponse updateCompany(String currentUserEmail, Long companyId, UpdateCompanyRequest request) {
        User currentUser = getUserByEmail(currentUserEmail);
        Company company = getCompanyByIdOrThrow(companyId);

        CompanyMember member = companyMemberRepository.findByIdUserIdAndIdCompanyId(currentUser.getId(), companyId)
                .orElseThrow(() -> new InvalidOperationException("Bạn không phải là thành viên của công ty này"));

        if (member.getRole() != CompanyMemberRole.OWNER && member.getRole() != CompanyMemberRole.ADMIN) {
            throw new InvalidOperationException(
                    "Chỉ người sở hữu hoặc quản trị viên mới có quyền cập nhật thông tin công ty");
        }

        if (request.getName() != null && !request.getName().trim().isEmpty()) {
            company.setName(request.getName().trim());
        }
        if (request.getLogoUrl() != null) {
            company.setLogoUrl(request.getLogoUrl());
        }
        if (request.getStatus() != null && !request.getStatus().trim().isEmpty()) {
            company.setStatus(request.getStatus().trim());
        }

        Company updatedCompany = companyRepository.save(company);
        return CompanyResponse.fromEntity(updatedCompany, member.getRole(), member.getJoinedAt());
    }

    @Override
    @Transactional
    public CompanyResponse switchCompany(String currentUserEmail, Long companyId) {
        User currentUser = getUserByEmail(currentUserEmail);
        Company company = getCompanyByIdOrThrow(companyId);

        if ("SUSPENDED".equalsIgnoreCase(company.getStatus())) {
            throw new InvalidOperationException("Không thể chuyển sang doanh nghiệp đang bị tạm khóa.");
        }

        CompanyMember member = companyMemberRepository.findByIdUserIdAndIdCompanyId(currentUser.getId(), companyId)
                .orElseThrow(() -> new InvalidOperationException("Bạn không thuộc công ty này"));

        if (member.getStatus() != CompanyMemberStatus.ACTIVE) {
            throw new InvalidOperationException(
                    "Bạn chưa chấp nhận lời mời hoặc tài khoản đang bị tạm ngưng tại công ty này");
        }

        currentUser.setCurrentCompanyId(companyId);
        userRepository.save(currentUser);

        return CompanyResponse.fromEntity(company, member.getRole(), member.getJoinedAt());
    }

    @Override
    @Transactional(readOnly = true)
    public List<CompanyMemberResponse> getCompanyMembers(String currentUserEmail, Long companyId) {
        User currentUser = getUserByEmail(currentUserEmail);
        Long targetCompanyId = resolveTargetCompanyId(companyId);

        CompanyMember currentMember = companyMemberRepository
                .findByIdUserIdAndIdCompanyId(currentUser.getId(), targetCompanyId)
                .orElseThrow(() -> new InvalidOperationException(
                        "Bạn không có quyền xem danh sách thành viên của công ty này"));

        if (currentMember.getStatus() != CompanyMemberStatus.ACTIVE) {
            throw new InvalidOperationException("Tài khoản của bạn không ở trạng thái hoạt động trong công ty này");
        }

        List<CompanyMember> members = companyMemberRepository.findByIdCompanyId(targetCompanyId);
        if (members.isEmpty()) {
            return List.of();
        }

        List<Long> userIds = members.stream()
                .map(m -> m.getId().getUserId())
                .collect(Collectors.toList());

        Map<Long, User> userMap = userRepository.findAllById(userIds).stream()
                .collect(Collectors.toMap(User::getId, Function.identity()));

        return members.stream()
                .map(m -> CompanyMemberResponse.fromEntity(m, userMap.get(m.getId().getUserId())))
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public CompanyMemberResponse addMember(String currentUserEmail, Long companyId, AddMemberRequest request) {
        User currentUser = getUserByEmail(currentUserEmail);
        Long targetCompanyId = resolveTargetCompanyId(companyId);
        // Khóa bi quan (PESSIMISTIC_WRITE) trên bản ghi Company để chống race condition
        // vượt quá maxUser khi nhiều request thêm thành viên cùng lúc
        Company company = companyRepository.findByIdForUpdate(targetCompanyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company", "id", targetCompanyId));

        CompanyMember inviterMember = getActiveAdminOrOwnerMember(currentUser, targetCompanyId,
                "Chỉ người sở hữu hoặc quản trị viên mới có quyền thêm thành viên vào công ty");

        validateHigherPriority(inviterMember.getRole(), request.getRole(),
                "Bạn chỉ được phép mời thành viên với vai trò thấp hơn mình");

        planLimitEnforcementService.validateCanAddMember(targetCompanyId);

        // Người dùng đã tồn tại trên hệ thống -> gửi lời mời trạng thái PENDING + gửi
        // email xác nhận
        User targetUser = getUserByEmail(request.getEmail());
        CompanyMember savedMember = saveOrReactivateMember(targetUser, targetCompanyId, request.getRole(),
                CompanyMemberStatus.PENDING);

        companyInvitationMailService.sendInvitationEmail(
                targetUser.getEmail(),
                targetUser.getFullName(),
                company.getName(),
                currentUser.getFullName(),
                request.getRole(),
                savedMember.getInvitationToken());

        return CompanyMemberResponse.fromEntity(savedMember, targetUser);
    }

    @Override
    @Transactional
    public void removeMember(String currentUserEmail, Long companyId, Long memberUserId) {
        User currentUser = getUserByEmail(currentUserEmail);
        Long targetCompanyId = resolveTargetCompanyId(companyId);
        getCompanyByIdOrThrow(targetCompanyId);

        CompanyMember inviterMember = getActiveAdminOrOwnerMember(currentUser, targetCompanyId,
                "Chỉ người sở hữu hoặc quản trị viên mới có quyền xóa thành viên");

        CompanyMember targetMember = companyMemberRepository.findByIdUserIdAndIdCompanyId(memberUserId, targetCompanyId)
                .orElseThrow(() -> new ResourceNotFoundException("CompanyMember", "userId", memberUserId));

        validateHigherPriority(inviterMember.getRole(), targetMember.getRole(),
                "Bạn chỉ được phép xóa thành viên có cấp bậc thấp hơn mình");

        companyMemberRepository.delete(targetMember);

        User targetUser = userRepository.findById(memberUserId).orElse(null);
        if (targetUser != null && targetCompanyId.equals(targetUser.getCurrentCompanyId())) {
            targetUser.setCurrentCompanyId(null);
            userRepository.save(targetUser);
        }
    }

    @Override
    @Transactional
    public CompanyMemberResponse updateMemberStatus(String currentUserEmail, Long companyId, Long memberUserId,
            UpdateMemberStatusRequest request) {
        User currentUser = getUserByEmail(currentUserEmail);
        Long targetCompanyId = resolveTargetCompanyId(companyId);
        if (request.getStatus() == CompanyMemberStatus.ACTIVE) {
            companyRepository.findByIdForUpdate(targetCompanyId)
                    .orElseThrow(() -> new ResourceNotFoundException("Company", "id", targetCompanyId));
        } else {
            getCompanyByIdOrThrow(targetCompanyId);
        }

        CompanyMember inviterMember = getActiveAdminOrOwnerMember(currentUser, targetCompanyId,
                "Chỉ người sở hữu hoặc quản trị viên mới có quyền cập nhật trạng thái thành viên");

        CompanyMember targetMember = companyMemberRepository.findByIdUserIdAndIdCompanyId(memberUserId, targetCompanyId)
                .orElseThrow(() -> new ResourceNotFoundException("CompanyMember", "userId", memberUserId));

        validateHigherPriority(inviterMember.getRole(), targetMember.getRole(),
                "Bạn chỉ được phép cập nhật trạng thái thành viên có cấp bậc thấp hơn mình");

        if (targetMember.getStatus() == CompanyMemberStatus.PENDING) {
            throw new InvalidOperationException(
                    "Thành viên này đang ở trạng thái chờ tự xác nhận lời mời tham gia công ty");
        }

        if (request.getStatus() == CompanyMemberStatus.ACTIVE
                && targetMember.getStatus() != CompanyMemberStatus.ACTIVE) {
            planLimitEnforcementService.validateCanAddMember(targetCompanyId);
        }

        targetMember.setStatus(request.getStatus());
        CompanyMember updatedMember = companyMemberRepository.save(targetMember);

        User targetUser = userRepository.findById(memberUserId).orElse(null);
        if (targetUser != null) {
            if (request.getStatus() == CompanyMemberStatus.INACTIVE
                    && targetCompanyId.equals(targetUser.getCurrentCompanyId())) {
                targetUser.setCurrentCompanyId(null);
                userRepository.save(targetUser);
            } else if (request.getStatus() == CompanyMemberStatus.ACTIVE && targetUser.getCurrentCompanyId() == null) {
                targetUser.setCurrentCompanyId(targetCompanyId);
                userRepository.save(targetUser);
            }
        }

        return CompanyMemberResponse.fromEntity(updatedMember, targetUser);
    }

    @Override
    @Transactional
    public CompanyMemberResponse createMemberAccount(String currentUserEmail, Long companyId,
            CreateMemberAccountRequest request) {
        User currentUser = getUserByEmail(currentUserEmail);
        Long targetCompanyId = resolveTargetCompanyId(companyId);
        // Khóa bi quan (PESSIMISTIC_WRITE) trên bản ghi Company để chống race condition
        // vượt quá maxUser khi tạo tài khoản đồng thời
        Company company = companyRepository.findByIdForUpdate(targetCompanyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company", "id", targetCompanyId));

        CompanyMember inviterMember = getActiveAdminOrOwnerMember(currentUser, targetCompanyId,
                "Chỉ người sở hữu hoặc quản trị viên mới có quyền tạo tài khoản thành viên");

        validateHigherPriority(inviterMember.getRole(), request.getRole(),
                "Bạn chỉ được phép cấp tài khoản với vai trò thấp hơn mình");

        planLimitEnforcementService.validateCanAddMember(targetCompanyId);

        User targetUser;
        CompanyMemberStatus initialStatus;
        var existingUserOpt = userRepository.findByEmail(request.getEmail());
        if (existingUserOpt.isPresent()) {
            // Người dùng đã tồn tại trên hệ thống -> cần bên kia xác nhận qua email
            // (PENDING)
            targetUser = existingUserOpt.get();
            initialStatus = CompanyMemberStatus.PENDING;
        } else {
            // Tài khoản mới hoàn toàn -> tạo mới và mặc định ACTIVE luôn
            targetUser = new User(
                    request.getEmail(),
                    passwordEncoder.encode(request.getPassword()),
                    request.getFullName(),
                    "ROLE_USER");
            targetUser.setCurrentCompanyId(targetCompanyId);
            targetUser = userRepository.save(targetUser);
            initialStatus = CompanyMemberStatus.ACTIVE;
        }

        CompanyMember savedMember = saveOrReactivateMember(targetUser, targetCompanyId, request.getRole(),
                initialStatus);
        if (initialStatus == CompanyMemberStatus.ACTIVE) {
            updateTargetUserCompanyIfNull(targetUser, targetCompanyId);
        } else {
            companyInvitationMailService.sendInvitationEmail(
                    targetUser.getEmail(),
                    targetUser.getFullName(),
                    company.getName(),
                    currentUser.getFullName(),
                    request.getRole(),
                    savedMember.getInvitationToken());
        }

        return CompanyMemberResponse.fromEntity(savedMember, targetUser);
    }

    @Override
    @Transactional
    public CompanyResponse acceptInvitationByToken(String token) {
        if (token == null || token.isBlank()) {
            throw new InvalidOperationException("Mã xác nhận lời mời không hợp lệ");
        }

        CompanyMember member = companyMemberRepository.findByInvitationToken(token.trim())
                .orElseThrow(() -> new InvalidOperationException("Link lời mời không tồn tại hoặc đã được sử dụng"));

        if (member.getStatus() != CompanyMemberStatus.PENDING) {
            throw new InvalidOperationException("Lời mời này không còn ở trạng thái chờ xác nhận");
        }

        if (member.getInvitationExpiresAt() != null && member.getInvitationExpiresAt().isBefore(LocalDateTime.now())) {
            throw new InvalidOperationException("Link lời mời đã hết hạn (quá 48 giờ). Vui lòng liên hệ quản trị viên gửi lại lời mời mới.");
        }

        Long companyId = member.getId().getCompanyId();
        Company company = companyRepository.findByIdForUpdate(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company", "id", companyId));

        if ("SUSPENDED".equalsIgnoreCase(company.getStatus())) {
            throw new InvalidOperationException("Doanh nghiệp này hiện đang bị tạm khóa, không thể chấp nhận lời mời");
        }

        planLimitEnforcementService.validateCanAddMember(companyId);

        member.setStatus(CompanyMemberStatus.ACTIVE);
        member.setInvitationToken(null);
        member.setInvitationExpiresAt(null);
        CompanyMember savedMember = companyMemberRepository.save(member);

        User invitedUser = userRepository.findById(member.getId().getUserId()).orElse(null);
        if (invitedUser != null) {
            updateTargetUserCompanyIfNull(invitedUser, companyId);
        }

        return CompanyResponse.fromEntity(company, savedMember.getRole(), savedMember.getJoinedAt());
    }

    @Override
    @Transactional
    public void rejectInvitationByToken(String token) {
        if (token == null || token.isBlank()) {
            throw new InvalidOperationException("Mã xác nhận lời mời không hợp lệ");
        }

        CompanyMember member = companyMemberRepository.findByInvitationToken(token.trim())
                .orElseThrow(() -> new InvalidOperationException("Link lời mời không tồn tại hoặc đã được sử dụng"));

        if (member.getStatus() != CompanyMemberStatus.PENDING) {
            throw new InvalidOperationException("Chỉ có thể từ chối lời mời đang ở trạng thái chờ xác nhận");
        }

        companyMemberRepository.delete(member);
    }
}
