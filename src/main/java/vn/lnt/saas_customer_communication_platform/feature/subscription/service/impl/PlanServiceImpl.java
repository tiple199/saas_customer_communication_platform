package vn.lnt.saas_customer_communication_platform.feature.subscription.service.impl;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.lnt.saas_customer_communication_platform.dto.PageResponse;
import vn.lnt.saas_customer_communication_platform.exception.DuplicateResourceException;
import vn.lnt.saas_customer_communication_platform.exception.InvalidOperationException;
import vn.lnt.saas_customer_communication_platform.exception.ResourceNotFoundException;
import vn.lnt.saas_customer_communication_platform.feature.auth.entity.User;
import vn.lnt.saas_customer_communication_platform.feature.auth.entity.UserRole;
import vn.lnt.saas_customer_communication_platform.feature.auth.repository.UserRepository;
import vn.lnt.saas_customer_communication_platform.feature.subscription.dto.CreatePlanRequest;
import vn.lnt.saas_customer_communication_platform.feature.subscription.dto.CompanySubscriptionResponse;
import vn.lnt.saas_customer_communication_platform.feature.subscription.dto.DowngradeSubscriptionRequest;
import vn.lnt.saas_customer_communication_platform.feature.subscription.dto.DowngradeSubscriptionResponse;
import vn.lnt.saas_customer_communication_platform.feature.subscription.dto.PlanResponse;
import vn.lnt.saas_customer_communication_platform.feature.subscription.dto.UpdatePlanRequest;
import vn.lnt.saas_customer_communication_platform.feature.subscription.dto.UpgradeCalculationResponse;
import vn.lnt.saas_customer_communication_platform.feature.subscription.entity.Plan;
import vn.lnt.saas_customer_communication_platform.feature.subscription.entity.PlanStatus;
import vn.lnt.saas_customer_communication_platform.feature.subscription.entity.Subscription;
import vn.lnt.saas_customer_communication_platform.feature.subscription.repository.PlanRepository;
import vn.lnt.saas_customer_communication_platform.feature.subscription.repository.SubscriptionRepository;
import vn.lnt.saas_customer_communication_platform.feature.channel.entity.Channel;
import vn.lnt.saas_customer_communication_platform.feature.channel.entity.ChannelStatus;
import vn.lnt.saas_customer_communication_platform.feature.channel.repository.ChannelRepository;
import vn.lnt.saas_customer_communication_platform.feature.company.entity.Company;
import vn.lnt.saas_customer_communication_platform.feature.company.entity.CompanyMember;
import vn.lnt.saas_customer_communication_platform.feature.company.entity.CompanyMemberRole;
import vn.lnt.saas_customer_communication_platform.feature.company.entity.CompanyMemberStatus;
import vn.lnt.saas_customer_communication_platform.feature.company.repository.CompanyMemberRepository;
import vn.lnt.saas_customer_communication_platform.feature.company.repository.CompanyRepository;
import vn.lnt.saas_customer_communication_platform.feature.company.security.CompanySecurityEvaluator;
import vn.lnt.saas_customer_communication_platform.config.tenant.TenantContext;
import vn.lnt.saas_customer_communication_platform.feature.subscription.service.PlanLimitEnforcementService;
import vn.lnt.saas_customer_communication_platform.feature.subscription.service.PlanService;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class PlanServiceImpl implements PlanService {

    private static final Logger log = LoggerFactory.getLogger(PlanServiceImpl.class);

    private final PlanRepository planRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final UserRepository userRepository;
    private final CompanyRepository companyRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final ChannelRepository channelRepository;
    private final CompanySecurityEvaluator companySecurityEvaluator;
    private final PlanLimitEnforcementService planLimitEnforcementService;

    public PlanServiceImpl(PlanRepository planRepository,
                           SubscriptionRepository subscriptionRepository,
                           UserRepository userRepository,
                           CompanyRepository companyRepository,
                           CompanyMemberRepository companyMemberRepository,
                           ChannelRepository channelRepository,
                           CompanySecurityEvaluator companySecurityEvaluator,
                           PlanLimitEnforcementService planLimitEnforcementService) {
        this.planRepository = planRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.userRepository = userRepository;
        this.companyRepository = companyRepository;
        this.companyMemberRepository = companyMemberRepository;
        this.channelRepository = channelRepository;
        this.companySecurityEvaluator = companySecurityEvaluator;
        this.planLimitEnforcementService = planLimitEnforcementService;
    }

    public static boolean isSuperAdminRole(UserRole role) {
        return role == UserRole.ROLE_SUPER_ADMIN;
    }

    private User getUserByEmail(String email) {
        if (email == null || email.trim().isEmpty()) {
            throw new InvalidOperationException("Bạn chưa đăng nhập");
        }
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", email));
    }

    private User validateSuperAdmin(String currentUserEmail) {
        User currentUser = getUserByEmail(currentUserEmail);
        if (!isSuperAdminRole(currentUser.getRole())) {
            throw new InvalidOperationException("Chỉ Super Admin mới có quyền quản lý gói dịch vụ (Plan)");
        }
        return currentUser;
    }

    private Plan getPlanByIdOrThrow(Long id) {
        return planRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Plan", "id", id));
    }

    @Override
    @Transactional
    public PlanResponse createPlan(String currentUserEmail, CreatePlanRequest request) {
        validateSuperAdmin(currentUserEmail);

        String trimmedName = request.getName().trim();
        if (planRepository.existsByNameIgnoreCase(trimmedName)) {
            throw new DuplicateResourceException("Plan", "name", trimmedName);
        }

        boolean aiEnabled = Boolean.TRUE.equals(request.getAiEnabled());
        int aiQuota = aiEnabled
                ? (request.getAiQuota() != null ? request.getAiQuota() : 0)
                : 0;

        Plan plan = new Plan();
        plan.setName(trimmedName);
        plan.setPrice(request.getPrice());
        plan.setMaxUser(request.getMaxUser());
        plan.setMaxChannel(request.getMaxChannel());
        plan.setAiEnabled(aiEnabled);
        plan.setAiQuota(aiQuota);
        plan.setStorageLimit(request.getStorageLimit());
        plan.setStatus(request.getStatus() != null ? request.getStatus() : PlanStatus.ACTIVE);

        Plan savedPlan = planRepository.save(plan);
        return PlanResponse.fromEntity(savedPlan);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PlanResponse> getAllPlans(String currentUserEmail, PlanStatus status) {
        validateSuperAdmin(currentUserEmail);

        List<Plan> plans = status != null
                ? planRepository.findByStatusOrderByPriceAsc(status)
                : planRepository.findAllByOrderByPriceAsc();

        return plans.stream()
                .map(PlanResponse::fromEntity)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<PlanResponse> getPlansPaged(String currentUserEmail, PlanStatus status, Pageable pageable) {
        validateSuperAdmin(currentUserEmail);

        int safePage = Math.max(pageable.getPageNumber(), 0);
        int safeSize = Math.min(Math.max(pageable.getPageSize(), 1), 100);
        Sort sort = pageable.getSort().isSorted()
                ? pageable.getSort()
                : Sort.by(Sort.Direction.ASC, "price");

        Pageable effectivePageable = PageRequest.of(safePage, safeSize, sort);
        Page<Plan> pageResult = status != null
                ? planRepository.findByStatus(status, effectivePageable)
                : planRepository.findAll(effectivePageable);

        List<PlanResponse> items = pageResult.getContent().stream()
                .map(PlanResponse::fromEntity)
                .collect(Collectors.toList());

        return new PageResponse<>(
                items,
                pageResult.getNumber(),
                pageResult.getSize(),
                pageResult.getTotalElements(),
                pageResult.getTotalPages()
        );
    }

    @Override
    @Transactional(readOnly = true)
    public List<PlanResponse> getActivePlans() {
        return planRepository.findByStatusOrderByPriceAsc(PlanStatus.ACTIVE).stream()
                .map(PlanResponse::fromEntity)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public PlanResponse getPlanById(String currentUserEmail, Long id) {
        User currentUser = getUserByEmail(currentUserEmail);
        Plan plan = getPlanByIdOrThrow(id);

        if (plan.getStatus() == PlanStatus.INACTIVE && !isSuperAdminRole(currentUser.getRole())) {
            throw new InvalidOperationException("Gói dịch vụ này hiện đã ngừng cung cấp");
        }

        return PlanResponse.fromEntity(plan);
    }

    @Override
    @Transactional
    public PlanResponse updatePlan(String currentUserEmail, Long id, UpdatePlanRequest request) {
        validateSuperAdmin(currentUserEmail);
        Plan plan = getPlanByIdOrThrow(id);

        if (request.getName() != null && !request.getName().trim().isEmpty()) {
            String trimmedName = request.getName().trim();
            if (planRepository.existsByNameIgnoreCaseAndIdNot(trimmedName, id)) {
                throw new DuplicateResourceException("Plan", "name", trimmedName);
            }
            plan.setName(trimmedName);
        }

        if (request.getPrice() != null) {
            plan.setPrice(request.getPrice());
        }
        if (request.getMaxUser() != null) {
            plan.setMaxUser(request.getMaxUser());
        }
        if (request.getMaxChannel() != null) {
            plan.setMaxChannel(request.getMaxChannel());
        }
        if (request.getAiEnabled() != null) {
            plan.setAiEnabled(request.getAiEnabled());
            if (!request.getAiEnabled() && request.getAiQuota() == null) {
                plan.setAiQuota(0);
            }
        }
        if (request.getAiQuota() != null) {
            plan.setAiQuota(Boolean.TRUE.equals(plan.getAiEnabled()) ? request.getAiQuota() : 0);
        }
        if (request.getStorageLimit() != null) {
            plan.setStorageLimit(request.getStorageLimit());
        }
        if (request.getStatus() != null) {
            plan.setStatus(request.getStatus());
        }

        Plan updatedPlan = planRepository.save(plan);
        return PlanResponse.fromEntity(updatedPlan);
    }

    @Override
    @Transactional
    public PlanResponse updatePlanStatus(String currentUserEmail, Long id, PlanStatus status) {
        validateSuperAdmin(currentUserEmail);
        Plan plan = getPlanByIdOrThrow(id);

        plan.setStatus(status);
        Plan updatedPlan = planRepository.save(plan);
        return PlanResponse.fromEntity(updatedPlan);
    }

    @Override
    @Transactional
    public void deletePlan(String currentUserEmail, Long id) {
        validateSuperAdmin(currentUserEmail);
        Plan plan = getPlanByIdOrThrow(id);

        if (subscriptionRepository.existsByPlanId(id) || subscriptionRepository.existsByPendingPlanId(id)) {
            throw new InvalidOperationException(
                    "Không thể xóa gói dịch vụ đang có công ty đăng ký sử dụng. Vui lòng chuyển trạng thái sang Ngừng hoạt động (INACTIVE)"
            );
        }

        planRepository.delete(plan);
    }

    private Long getCurrentTenantIdOrThrow() {
        Long targetCompanyId = TenantContext.getTenantId();
        if (targetCompanyId == null) {
            throw new InvalidOperationException("Bạn chưa chọn công ty hoạt động");
        }
        return targetCompanyId;
    }

    @Override
    @Transactional
    public CompanySubscriptionResponse getCompanyCurrentSubscription(String currentUserEmail) {
        User currentUser = getUserByEmail(currentUserEmail);
        Long targetCompanyId = getCurrentTenantIdOrThrow();

        if (!isSuperAdminRole(currentUser.getRole()) && !companySecurityEvaluator.isMember(currentUser.getId(), targetCompanyId)) {
            throw new InvalidOperationException("Bạn không có quyền truy cập thông tin gói cước của công ty này");
        }

        Subscription sub = subscriptionRepository.findFirstByCompanyIdAndStatusOrderByEndAtDesc(targetCompanyId, "ACTIVE")
                .or(() -> subscriptionRepository.findFirstByCompanyIdOrderByCreatedAtDesc(targetCompanyId))
                .orElse(null);

        LocalDateTime now = LocalDateTime.now();

        // Nếu gói cước trả phí hiện tại đã quá ngày hết hạn (endAt), kích hoạt gói pendingPlan hoặc về gói mặc định Starter (Miễn phí)
        if (sub != null && sub.getPlan() != null && sub.getPlan().getPrice().compareTo(java.math.BigDecimal.ZERO) > 0) {
            if (sub.getEndAt() != null && sub.getEndAt().isBefore(now)) {
                Plan nextPlan = null;
                if (sub.getPendingPlanId() != null) {
                    nextPlan = planRepository.findById(sub.getPendingPlanId()).orElse(null);
                }
                if (nextPlan == null) {
                    nextPlan = planRepository.findByStatusOrderByPriceAsc(PlanStatus.ACTIVE).stream()
                            .findFirst()
                            .orElse(null);
                }
                if (nextPlan != null) {
                    sub.setPlan(nextPlan);
                    sub.setStatus("ACTIVE");
                    sub.setStartAt(now);
                    if (nextPlan.getPrice().compareTo(java.math.BigDecimal.ZERO) == 0) {
                        sub.setEndAt(null); // Gói free duy trì vĩnh viễn (không giới hạn thời gian)
                    } else {
                        sub.setEndAt(now.plusMonths(1)); // Gói trả phí
                    }
                    sub.setPendingPlanId(null);
                    sub.setPendingDurationMonths(null);
                    sub = subscriptionRepository.save(sub);
                    enforcePlanLimitsOnDowngrade(targetCompanyId, nextPlan);
                }
            }
        }

        if (sub == null) {
            // Nếu công ty chưa có subscription nào trong DB, tạo và trả về gói mặc định Starter (miễn phí)
            Plan defaultPlan = planRepository.findByStatusOrderByPriceAsc(PlanStatus.ACTIVE).stream()
                    .findFirst()
                    .orElse(null);

            CompanySubscriptionResponse mockResp = new CompanySubscriptionResponse();
            mockResp.setCompanyId(targetCompanyId);
            mockResp.setStatus("ACTIVE");
            mockResp.setPlan(PlanResponse.fromEntity(defaultPlan));
            mockResp.setUsage(planLimitEnforcementService.getCompanyUsageStats(targetCompanyId));
            return mockResp;
        }

        PlanResponse pendingPlanResp = null;
        if (sub.getPendingPlanId() != null) {
            pendingPlanResp = planRepository.findById(sub.getPendingPlanId())
                    .map(PlanResponse::fromEntity)
                    .orElse(null);
        }

        CompanySubscriptionResponse resp = CompanySubscriptionResponse.fromEntity(sub, pendingPlanResp);
        if (resp != null) {
            resp.setUsage(planLimitEnforcementService.getCompanyUsageStats(targetCompanyId));
        }
        return resp;
    }

    @Override
    @Transactional(readOnly = true)
    public UpgradeCalculationResponse calculateUpgradeAmount(String currentUserEmail, Long targetPlanId, Integer durationMonths) {
        User currentUser = getUserByEmail(currentUserEmail);
        Long targetCompanyId = getCurrentTenantIdOrThrow();

        if (!isSuperAdminRole(currentUser.getRole()) && !companySecurityEvaluator.isOwnerOrAdmin(currentUser.getId(), targetCompanyId)) {
            throw new InvalidOperationException("Bạn không có quyền xem thông tin nâng cấp của công ty này");
        }

        Plan targetPlan = planRepository.findById(targetPlanId)
                .orElseThrow(() -> new ResourceNotFoundException("Plan", "id", targetPlanId));

        Subscription currentSub = subscriptionRepository.findFirstByCompanyIdAndStatusOrderByEndAtDesc(targetCompanyId, "ACTIVE")
                .or(() -> subscriptionRepository.findFirstByCompanyIdOrderByCreatedAtDesc(targetCompanyId))
                .orElse(null);

        java.time.LocalDateTime now = java.time.LocalDateTime.now();
        java.math.BigDecimal rawUnusedCredit = java.math.BigDecimal.ZERO;
        long remainingDays = 0;

        // 1. Tính tiền thừa (Proration) trước nếu gói hiện tại có phí và còn ngày sử dụng
        if (currentSub != null && currentSub.getPlan() != null
                && currentSub.getPlan().getPrice().compareTo(java.math.BigDecimal.ZERO) > 0
                && currentSub.getEndAt() != null && currentSub.getEndAt().isAfter(now)) {

            java.time.Duration durationRemaining = java.time.Duration.between(now, currentSub.getEndAt());
            remainingDays = Math.max(1, durationRemaining.toDays());

            // Đơn giá mỗi ngày của gói cũ = Giá 1 tháng / 30 ngày
            java.math.BigDecimal dailyRate = currentSub.getPlan().getPrice()
                    .divide(java.math.BigDecimal.valueOf(30), 4, java.math.RoundingMode.HALF_UP);

            rawUnusedCredit = dailyRate.multiply(java.math.BigDecimal.valueOf(remainingDays))
                    .setScale(0, java.math.RoundingMode.DOWN);
        }

        // 2. Chỉ bắt buộc chu kỳ 12 tháng khi tiền thừa gói cũ >= giá 1 tháng của gói mới
        boolean requireAnnual = targetPlan.getPrice().compareTo(java.math.BigDecimal.ZERO) > 0
                && rawUnusedCredit.compareTo(targetPlan.getPrice()) >= 0;

        int months = (durationMonths != null && (durationMonths == 1 || durationMonths == 12))
                ? durationMonths
                : (requireAnnual ? 12 : 1);
        if (requireAnnual) {
            months = 12;
        }

        java.math.BigDecimal fullNewPlanAmount = targetPlan.getPrice().multiply(java.math.BigDecimal.valueOf(months));
        // Không để tiền thừa vượt quá giá trị gói mới
        java.math.BigDecimal unusedCredit = rawUnusedCredit.compareTo(fullNewPlanAmount) > 0
                ? fullNewPlanAmount
                : rawUnusedCredit;

        java.math.BigDecimal finalAmount = fullNewPlanAmount.subtract(unusedCredit);

        UpgradeCalculationResponse resp = new UpgradeCalculationResponse();
        resp.setTargetPlanId(targetPlan.getId());
        resp.setTargetPlanName(targetPlan.getName());
        resp.setTargetPlanPrice(targetPlan.getPrice());
        resp.setDurationMonths(months);
        resp.setFullNewPlanAmount(fullNewPlanAmount);
        resp.setUnusedCreditAmount(unusedCredit);
        resp.setRemainingDays(remainingDays);
        resp.setFinalAmountToPay(finalAmount);
        resp.setAnnualOnly(requireAnnual);
        if (requireAnnual) {
            resp.setAnnualOnlyReason("Số dư khấu trừ từ gói hiện tại (còn " + remainingDays + " ngày) lớn hơn giá 1 tháng của gói mới. Hệ thống áp dụng chu kỳ 1 Năm (12 Tháng) để bảo toàn trọn vẹn giá trị khấu trừ của bạn.");
        }
        return resp;
    }

    @Override
    @Transactional
    public DowngradeSubscriptionResponse requestDowngradeSubscription(String currentUserEmail, DowngradeSubscriptionRequest request) {
        User currentUser = getUserByEmail(currentUserEmail);
        Long targetCompanyId = getCurrentTenantIdOrThrow();

        if (!isSuperAdminRole(currentUser.getRole()) && !companySecurityEvaluator.isOwnerOrAdmin(currentUser.getId(), targetCompanyId)) {
            throw new InvalidOperationException("Chỉ chủ sở hữu (Owner) hoặc quản trị viên (Admin) của công ty mới có quyền hạ cấp gói dịch vụ");
        }

        Plan targetPlan = planRepository.findById(request.getTargetPlanId())
                .orElseThrow(() -> new ResourceNotFoundException("Plan", "id", request.getTargetPlanId()));

        if (targetPlan.getStatus() != PlanStatus.ACTIVE) {
            throw new InvalidOperationException("Gói dịch vụ muốn hạ cấp hiện không còn hoạt động");
        }

        Subscription currentSub = subscriptionRepository.findFirstByCompanyIdAndStatusOrderByEndAtDesc(targetCompanyId, "ACTIVE")
                .or(() -> subscriptionRepository.findFirstByCompanyIdOrderByCreatedAtDesc(targetCompanyId))
                .orElse(null);

        Plan currentPlan = currentSub != null ? currentSub.getPlan() : null;

        if (currentPlan != null && currentPlan.getId().equals(targetPlan.getId())) {
            throw new InvalidOperationException("Công ty của bạn hiện đang sử dụng gói này rồi");
        }

        // Kiểm tra nếu giá gói muốn hạ lại lớn hơn gói hiện tại
        if (currentPlan != null && targetPlan.getPrice().compareTo(currentPlan.getPrice()) >= 0) {
            throw new InvalidOperationException("Gói được chọn có mức giá cao hơn hoặc tương đương gói hiện tại. Vui lòng sử dụng tính năng Nâng cấp gói.");
        }

        // Đối với gói trả phí (VD: Enterprise -> Pro), bắt buộc phải qua luồng thanh toán trước khi giữ trạng thái chuyển gói
        if (targetPlan.getPrice() != null && targetPlan.getPrice().compareTo(java.math.BigDecimal.ZERO) > 0) {
            throw new InvalidOperationException("Chuyển sang gói trả phí cần hoàn tất thanh toán trước khi giữ trạng thái chuyển gói. Vui lòng sử dụng luồng thanh toán.");
        }

        // Kiểm tra giới hạn tài nguyên trước khi cho phép hạ cấp
        long activeMembersCount = companyMemberRepository.countByIdCompanyIdAndStatus(targetCompanyId, CompanyMemberStatus.ACTIVE);
        if (targetPlan.getMaxUser() != null && activeMembersCount > targetPlan.getMaxUser()) {
            throw new InvalidOperationException(
                    String.format("Không thể hạ cấp: Công ty hiện đang có %d thành viên hoạt động, vượt quá giới hạn tối đa (%d thành viên) của gói %s. Vui lòng giảm bớt thành viên trước.",
                            activeMembersCount, targetPlan.getMaxUser(), targetPlan.getName())
            );
        }

        long channelsCount = channelRepository.countByCompanyId(targetCompanyId);
        if (targetPlan.getMaxChannel() != null && channelsCount > targetPlan.getMaxChannel()) {
            throw new InvalidOperationException(
                    String.format("Không thể hạ cấp: Công ty hiện đang kết nối %d kênh, vượt quá giới hạn tối đa (%d kênh) của gói %s. Vui lòng gỡ bớt kênh trước.",
                            channelsCount, targetPlan.getMaxChannel(), targetPlan.getName())
            );
        }

        java.time.LocalDateTime now = java.time.LocalDateTime.now();
        java.time.LocalDateTime effectiveDate;

        // Nếu công ty chưa có subscription hoặc gói hiện tại là Miễn phí hoặc gói đã hết hạn -> Hạ cấp ngay lập tức
        boolean immediateDowngrade = currentSub == null
                || currentSub.getEndAt() == null
                || currentSub.getEndAt().isBefore(now)
                || (currentPlan != null && currentPlan.getPrice().compareTo(java.math.BigDecimal.ZERO) == 0);

        if (immediateDowngrade) {
            if (currentSub == null) {
                Company company = companyRepository.findById(targetCompanyId)
                        .orElseThrow(() -> new ResourceNotFoundException("Company", "id", targetCompanyId));
                currentSub = new Subscription();
                currentSub.setCompany(company);
            }
            currentSub.setPlan(targetPlan);
            currentSub.setStatus("ACTIVE");
            currentSub.setStartAt(now);
            currentSub.setEndAt(targetPlan.getPrice().compareTo(java.math.BigDecimal.ZERO) == 0 ? null : now.plusMonths(1)); // Gói free duy trì vĩnh viễn
            currentSub.setPendingPlanId(null);
            currentSub.setPendingDurationMonths(null);
            subscriptionRepository.save(currentSub);
            effectiveDate = now;
        } else {
            // Đặt lịch hạ cấp xuống gói Miễn phí vào cuối chu kỳ hiện tại
            currentSub.setPendingPlanId(targetPlan.getId());
            currentSub.setPendingDurationMonths(null);
            subscriptionRepository.save(currentSub);
            effectiveDate = currentSub.getEndAt();
        }

        DowngradeSubscriptionResponse resp = new DowngradeSubscriptionResponse();
        resp.setSubscriptionId(currentSub.getId());
        resp.setCompanyId(targetCompanyId);
        resp.setCurrentPlan(PlanResponse.fromEntity(currentPlan));
        resp.setPendingPlan(PlanResponse.fromEntity(targetPlan));
        resp.setEffectiveDate(effectiveDate);
        resp.setMessage(immediateDowngrade
                ? "Đã hạ cấp sang gói " + targetPlan.getName() + " thành công"
                : "Đã ghi nhận yêu cầu hạ cấp sang gói " + targetPlan.getName() + ". Gói mới sẽ chính thức có hiệu lực vào cuối chu kỳ hiện tại (" + effectiveDate.toLocalDate() + ").");

        return resp;
    }

    @Override
    @Transactional
    public int processExpiredSubscriptions() {
        java.time.LocalDateTime now = java.time.LocalDateTime.now();
        List<Subscription> expiredList = subscriptionRepository.findExpiredPaidSubscriptions(now);

        if (expiredList.isEmpty()) {
            log.info("Không có gói cước trả phí nào hết hạn cần xử lý tại thời điểm: {}", now);
            return 0;
        }

        log.info("Tìm thấy {} gói cước trả phí đã hết hạn cần xử lý...", expiredList.size());
        int processedCount = 0;

        Plan defaultFreePlan = planRepository.findByStatusOrderByPriceAsc(PlanStatus.ACTIVE).stream()
                .findFirst()
                .orElse(null);

        for (Subscription sub : expiredList) {
            try {
                Long companyId = sub.getCompany() != null ? sub.getCompany().getId() : null;
                String oldPlanName = sub.getPlan() != null ? sub.getPlan().getName() : "Unknown";

                Plan targetPlan = null;
                if (sub.getPendingPlanId() != null) {
                    targetPlan = planRepository.findById(sub.getPendingPlanId()).orElse(null);
                }

                if (targetPlan == null) {
                    targetPlan = defaultFreePlan;
                }

                if (targetPlan != null) {
                    int pendingMonths = (sub.getPendingDurationMonths() != null && sub.getPendingDurationMonths() > 0)
                            ? sub.getPendingDurationMonths()
                            : 1;
                    sub.setPlan(targetPlan);
                    sub.setStatus("ACTIVE");
                    sub.setStartAt(now);
                    if (targetPlan.getPrice().compareTo(java.math.BigDecimal.ZERO) == 0) {
                        sub.setEndAt(null); // Gói free duy trì vĩnh viễn (không giới hạn thời gian)
                    } else {
                        sub.setEndAt(now.plusMonths(pendingMonths));
                    }
                    sub.setPendingPlanId(null);
                    sub.setPendingDurationMonths(null);
                    subscriptionRepository.save(sub);

                    // Siết tài nguyên (kênh, AI trên kênh, thành viên) theo giới hạn của gói mới
                    enforcePlanLimitsOnDowngrade(companyId, targetPlan);

                    log.info("Đã xử lý hết hạn thành công cho công ty ID [{}]: chuyển từ gói [{}] sang gói [{}]",
                            companyId, oldPlanName, targetPlan.getName());
                    processedCount++;
                }
            } catch (Exception ex) {
                log.error("Lỗi khi xử lý hết hạn subscription ID [{}]: {}", sub.getId(), ex.getMessage(), ex);
            }
        }

        return processedCount;
    }

    /**
     * Đồng bộ và tạm khóa tài nguyên vượt hạn mức khi công ty chuyển xuống gói có giới hạn thấp hơn
     * (tắt AI trên kênh nếu gói mới không hỗ trợ AI, tạm khóa kênh dư và thành viên dư).
     */
    private void enforcePlanLimitsOnDowngrade(Long companyId, Plan targetPlan) {
        if (companyId == null || targetPlan == null) {
            return;
        }

        boolean aiAllowed = Boolean.TRUE.equals(targetPlan.getAiEnabled());
        Integer maxChannel = targetPlan.getMaxChannel();
        List<Channel> channels = channelRepository.findByCompanyId(companyId);
        int activeChannelCount = 0;

        for (Channel channel : channels) {
            boolean modified = false;

            if (!aiAllowed && Boolean.TRUE.equals(channel.getAiEnabled())) {
                channel.setAiEnabled(false);
                modified = true;
            }

            if (channel.getStatus() == ChannelStatus.ACTIVE) {
                if (maxChannel != null && activeChannelCount >= maxChannel) {
                    channel.setStatus(ChannelStatus.INACTIVE);
                    modified = true;
                    log.info("Tạm khóa kênh [{}] do vượt hạn mức ({}) của gói mới [{}] cho công ty [{}]",
                            channel.getName(), maxChannel, targetPlan.getName(), companyId);
                } else {
                    activeChannelCount++;
                }
            }

            if (modified) {
                channelRepository.save(channel);
            }
        }

        Integer maxUser = targetPlan.getMaxUser();
        if (maxUser != null && maxUser > 0) {
            List<CompanyMember> activeMembers = companyMemberRepository.findByIdCompanyId(companyId).stream()
                    .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                    .sorted(Comparator
                            .comparingInt((CompanyMember m) -> m.getRole() != null ? m.getRole().getPriority() : 0)
                            .reversed()
                            .thenComparing(m -> m.getJoinedAt() != null ? m.getJoinedAt() : LocalDateTime.MAX))
                    .collect(Collectors.toList());

            if (activeMembers.size() > maxUser) {
                int kept = 0;
                for (CompanyMember member : activeMembers) {
                    if (member.getRole() == CompanyMemberRole.OWNER || kept < maxUser) {
                        kept++;
                    } else {
                        member.setStatus(CompanyMemberStatus.INACTIVE);
                        companyMemberRepository.save(member);
                        log.info("Tạm khóa thành viên userId=[{}] do vượt hạn mức ({}) của gói mới [{}] cho công ty [{}]",
                                member.getId() != null ? member.getId().getUserId() : null,
                                maxUser, targetPlan.getName(), companyId);
                    }
                }
            }
        }
    }

    @Override
    @Transactional(readOnly = true)
    public int checkExpiringSubscriptions() {
        java.time.LocalDateTime now = java.time.LocalDateTime.now();
        java.time.LocalDateTime in3Days = now.plusDays(3);
        List<Subscription> expiringSoon = subscriptionRepository.findExpiringPaidSubscriptions(now, in3Days);

        for (Subscription sub : expiringSoon) {
            Long companyId = sub.getCompany() != null ? sub.getCompany().getId() : null;
            String planName = sub.getPlan() != null ? sub.getPlan().getName() : "Unknown";
            long daysLeft = java.time.Duration.between(now, sub.getEndAt()).toDays();
            log.warn("CẢNH BÁO HẾT HẠN: Công ty ID [{}] đang dùng gói [{}] sẽ hết hạn sau {} ngày (vào ngày {}).",
                    companyId, planName, Math.max(0, daysLeft), sub.getEndAt().toLocalDate());
        }

        return expiringSoon.size();
    }
}

