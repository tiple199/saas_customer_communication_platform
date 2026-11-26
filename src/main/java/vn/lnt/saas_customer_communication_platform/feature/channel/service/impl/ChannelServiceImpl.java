package vn.lnt.saas_customer_communication_platform.feature.channel.service.impl;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.lnt.saas_customer_communication_platform.config.tenant.TenantContext;
import vn.lnt.saas_customer_communication_platform.dto.PageResponse;
import vn.lnt.saas_customer_communication_platform.exception.InvalidOperationException;
import vn.lnt.saas_customer_communication_platform.exception.ResourceNotFoundException;
import vn.lnt.saas_customer_communication_platform.feature.auth.entity.User;
import vn.lnt.saas_customer_communication_platform.feature.auth.repository.UserRepository;
import vn.lnt.saas_customer_communication_platform.feature.channel.dto.ChannelResponse;
import vn.lnt.saas_customer_communication_platform.feature.channel.dto.CreateChannelRequest;
import vn.lnt.saas_customer_communication_platform.feature.channel.dto.UpdateChannelRequest;
import vn.lnt.saas_customer_communication_platform.feature.channel.entity.Channel;
import vn.lnt.saas_customer_communication_platform.feature.channel.entity.ChannelStatus;
import vn.lnt.saas_customer_communication_platform.feature.channel.repository.ChannelRepository;
import vn.lnt.saas_customer_communication_platform.feature.channel.service.ChannelService;
import vn.lnt.saas_customer_communication_platform.feature.company.entity.Company;
import vn.lnt.saas_customer_communication_platform.feature.company.entity.CompanyMember;
import vn.lnt.saas_customer_communication_platform.feature.company.entity.CompanyMemberRole;
import vn.lnt.saas_customer_communication_platform.feature.company.entity.CompanyMemberStatus;
import vn.lnt.saas_customer_communication_platform.feature.company.repository.CompanyMemberRepository;
import vn.lnt.saas_customer_communication_platform.feature.company.repository.CompanyRepository;
import vn.lnt.saas_customer_communication_platform.feature.channel.strategy.ChannelStrategy;
import vn.lnt.saas_customer_communication_platform.feature.channel.strategy.ChannelStrategyFactory;
import vn.lnt.saas_customer_communication_platform.feature.conversation.entity.Conversation;
import vn.lnt.saas_customer_communication_platform.feature.conversation.entity.ConversationStatus;
import vn.lnt.saas_customer_communication_platform.feature.conversation.entity.HandlingMode;
import vn.lnt.saas_customer_communication_platform.feature.conversation.repository.ConversationRepository;
import vn.lnt.saas_customer_communication_platform.feature.knowledgebase.repository.KnowledgeBaseRepository;
import vn.lnt.saas_customer_communication_platform.feature.subscription.service.PlanLimitEnforcementService;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class ChannelServiceImpl implements ChannelService {

    private final ChannelRepository channelRepository;
    private final UserRepository userRepository;
    private final CompanyRepository companyRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final ChannelStrategyFactory channelStrategyFactory;
    private final ConversationRepository conversationRepository;
    private final PlanLimitEnforcementService planLimitEnforcementService;
    private final KnowledgeBaseRepository knowledgeBaseRepository;

    public ChannelServiceImpl(ChannelRepository channelRepository,
                              UserRepository userRepository,
                              CompanyRepository companyRepository,
                              CompanyMemberRepository companyMemberRepository,
                              ChannelStrategyFactory channelStrategyFactory,
                              ConversationRepository conversationRepository,
                              PlanLimitEnforcementService planLimitEnforcementService,
                              KnowledgeBaseRepository knowledgeBaseRepository) {
        this.channelRepository = channelRepository;
        this.userRepository = userRepository;
        this.companyRepository = companyRepository;
        this.companyMemberRepository = companyMemberRepository;
        this.channelStrategyFactory = channelStrategyFactory;
        this.conversationRepository = conversationRepository;
        this.planLimitEnforcementService = planLimitEnforcementService;
        this.knowledgeBaseRepository = knowledgeBaseRepository;
    }

    @Override
    @Transactional
    public ChannelResponse createChannel(String currentUserEmail, Long companyId, CreateChannelRequest request) {
        User currentUser = getUserByEmail(currentUserEmail);
        Long targetCompanyId = resolveTargetCompanyId(companyId);
        Company company = getCompanyByIdOrThrow(targetCompanyId);

        // Chỉ OWNER hoặc ADMIN của công ty mới được phép tạo Channel
        validateActiveAdminOrOwner(currentUser.getId(), targetCompanyId, "Chỉ quản trị viên hoặc chủ công ty mới có quyền tạo kênh kết nối");

        // Enforce Plan Limits: maxChannel & aiEnabled
        planLimitEnforcementService.validateCanCreateChannel(targetCompanyId, request.getAiEnabled());
        if (Boolean.TRUE.equals(request.getAiEnabled())) {
            validateHasKnowledgeBase(targetCompanyId);
        }

        // Kiểm tra trùng tên channel trong công ty
        if (channelRepository.existsByCompanyIdAndName(targetCompanyId, request.getName().trim())) {
            throw new InvalidOperationException("Tên kênh kết nối đã tồn tại trong công ty này");
        }

        // Tìm strategy tương ứng với loại channel
        ChannelStrategy strategy = channelStrategyFactory.getStrategy(request.getType());

        Channel channel = new Channel();
        channel.setChannelKey(Channel.generateChannelKey());
        channel.setName(request.getName().trim());
        channel.setType(request.getType());
        channel.setStatus(ChannelStatus.ACTIVE);
        channel.setAiEnabled(request.getAiEnabled() != null ? request.getAiEnabled() : false);
        channel.setCompany(company);

        // Áp dụng Strategy để khởi tạo cấu hình theo loại channel
        strategy.initChannel(channel, request);

        Channel savedChannel = channelRepository.save(channel);
        return ChannelResponse.fromEntity(savedChannel);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ChannelResponse> getChannels(String currentUserEmail, Long companyId) {
        User currentUser = getUserByEmail(currentUserEmail);
        Long targetCompanyId = resolveTargetCompanyId(companyId);

        // Thành viên ACTIVE của công ty có quyền xem danh sách channel
        validateActiveCompanyMember(currentUser.getId(), targetCompanyId);

        return channelRepository.findByCompanyId(targetCompanyId)
                .stream()
                .map(ChannelResponse::fromEntity)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<ChannelResponse> getChannelsPaged(String currentUserEmail, Long companyId, Pageable pageable) {
        User currentUser = getUserByEmail(currentUserEmail);
        Long targetCompanyId = resolveTargetCompanyId(companyId);

        validateActiveCompanyMember(currentUser.getId(), targetCompanyId);

        int validPage = Math.max(pageable.getPageNumber(), 0);
        int validSize = pageable.getPageSize() <= 0 ? 20 : Math.min(pageable.getPageSize(), 100);
        Sort sort = pageable.getSort().isSorted() ? pageable.getSort() : Sort.by(Sort.Direction.DESC, "createdAt");
        Pageable safePageable = PageRequest.of(validPage, validSize, sort);

        Page<Channel> channelPage = channelRepository.findByCompanyId(targetCompanyId, safePageable);
        List<ChannelResponse> content = channelPage.getContent()
                .stream()
                .map(ChannelResponse::fromEntity)
                .collect(Collectors.toList());

        return new PageResponse<>(
                content,
                channelPage.getNumber(),
                channelPage.getSize(),
                channelPage.getTotalElements(),
                channelPage.getTotalPages()
        );
    }

    @Override
    @Transactional(readOnly = true)
    public ChannelResponse getChannelById(String currentUserEmail, Long companyId, Long channelId) {
        User currentUser = getUserByEmail(currentUserEmail);
        Long targetCompanyId = resolveTargetCompanyId(companyId);

        validateActiveCompanyMember(currentUser.getId(), targetCompanyId);

        Channel channel = channelRepository.findByIdAndCompanyId(channelId, targetCompanyId)
                .orElseThrow(() -> new ResourceNotFoundException("Channel", "id", channelId));

        return ChannelResponse.fromEntity(channel);
    }

    @Override
    @Transactional(readOnly = true)
    public ChannelResponse getChannelByKey(String currentUserEmail, Long companyId, String channelKey) {
        User currentUser = getUserByEmail(currentUserEmail);
        Long targetCompanyId = resolveTargetCompanyId(companyId);

        validateActiveCompanyMember(currentUser.getId(), targetCompanyId);

        Channel channel = channelRepository.findByChannelKeyAndCompanyId(channelKey, targetCompanyId)
                .orElseThrow(() -> new ResourceNotFoundException("Channel", "channelKey", channelKey));

        return ChannelResponse.fromEntity(channel);
    }

    @Override
    @Transactional
    public ChannelResponse updateChannel(String currentUserEmail, Long companyId, Long channelId, UpdateChannelRequest request) {
        User currentUser = getUserByEmail(currentUserEmail);
        Long targetCompanyId = resolveTargetCompanyId(companyId);

        validateActiveAdminOrOwner(currentUser.getId(), targetCompanyId, "Chỉ quản trị viên hoặc chủ công ty mới có quyền cập nhật kênh kết nối");

        Channel channel = channelRepository.findByIdAndCompanyId(channelId, targetCompanyId)
                .orElseThrow(() -> new ResourceNotFoundException("Channel", "id", channelId));

        if (request.getName() != null && !request.getName().isBlank()) {
            String newName = request.getName().trim();
            if (channelRepository.existsByCompanyIdAndNameAndIdNot(targetCompanyId, newName, channelId)) {
                throw new InvalidOperationException("Tên kênh kết nối đã tồn tại trong công ty này");
            }
            channel.setName(newName);
        }

        if (request.getType() != null) {
            channel.setType(request.getType());
        }

        if (request.getStatus() != null) {
            if (request.getStatus() == ChannelStatus.ACTIVE && channel.getStatus() != ChannelStatus.ACTIVE) {
                planLimitEnforcementService.validateCanActivateChannel(targetCompanyId);
            }
            channel.setStatus(request.getStatus());
        }

        if (request.getAiEnabled() != null) {
            if (Boolean.TRUE.equals(request.getAiEnabled()) && !Boolean.TRUE.equals(channel.getAiEnabled())) {
                planLimitEnforcementService.validateCanEnableChannelAi(targetCompanyId);
                validateHasKnowledgeBase(targetCompanyId);
            }
            channel.setAiEnabled(request.getAiEnabled());
        }

        // Áp dụng Strategy để xử lý cập nhật theo loại channel tương ứng
        ChannelStrategy strategy = channelStrategyFactory.getStrategy(channel.getType());
        strategy.updateChannel(channel, request);

        Channel updatedChannel = channelRepository.save(channel);
        if (request.getAiEnabled() != null) {
            syncChannelConversationsAiMode(updatedChannel.getId(), Boolean.TRUE.equals(updatedChannel.getAiEnabled()));
        }
        return ChannelResponse.fromEntity(updatedChannel);
    }

    @Override
    @Transactional
    public ChannelResponse updateChannelAi(String currentUserEmail, Long companyId, Long channelId, boolean enabled) {
        User currentUser = getUserByEmail(currentUserEmail);
        Long targetCompanyId = resolveTargetCompanyId(companyId);

        validateActiveAdminOrOwner(currentUser.getId(), targetCompanyId, "Chỉ quản trị viên hoặc chủ công ty mới có quyền bật/tắt AI cho kênh kết nối");

        Channel channel = channelRepository.findByIdAndCompanyId(channelId, targetCompanyId)
                .orElseThrow(() -> new ResourceNotFoundException("Channel", "id", channelId));

        if (enabled && !Boolean.TRUE.equals(channel.getAiEnabled())) {
            planLimitEnforcementService.validateCanEnableChannelAi(targetCompanyId);
            validateHasKnowledgeBase(targetCompanyId);
        }

        channel.setAiEnabled(enabled);
        Channel savedChannel = channelRepository.save(channel);
        syncChannelConversationsAiMode(savedChannel.getId(), enabled);
        return ChannelResponse.fromEntity(savedChannel);
    }

    private void syncChannelConversationsAiMode(Long channelId, boolean aiEnabled) {
        List<Conversation> conversations = conversationRepository.findByChannelId(channelId);
        for (Conversation conv : conversations) {
            if (conv.getStatus() == ConversationStatus.CLOSED) {
                continue;
            }
            if (aiEnabled
                    && conv.getAssigneeId() == null
                    && conv.getStatus() != ConversationStatus.PENDING
                    && conv.getHandlingMode() != HandlingMode.AI) {
                conv.setHandlingMode(HandlingMode.AI);
                conversationRepository.save(conv);
            } else if (!aiEnabled && conv.getHandlingMode() == HandlingMode.AI) {
                conv.setHandlingMode(HandlingMode.HUMAN);
                conversationRepository.save(conv);
            }
        }
    }

    @Override
    @Transactional
    public ChannelResponse regenerateChannelKey(String currentUserEmail, Long companyId, Long channelId) {
        User currentUser = getUserByEmail(currentUserEmail);
        Long targetCompanyId = resolveTargetCompanyId(companyId);

        validateActiveAdminOrOwner(currentUser.getId(), targetCompanyId, "Chỉ quản trị viên hoặc chủ công ty mới có quyền tạo lại khóa kênh kết nối");

        Channel channel = channelRepository.findByIdAndCompanyId(channelId, targetCompanyId)
                .orElseThrow(() -> new ResourceNotFoundException("Channel", "id", channelId));

        channel.setChannelKey(Channel.generateChannelKey());
        Channel savedChannel = channelRepository.save(channel);
        return ChannelResponse.fromEntity(savedChannel);
    }

    @Override
    @Transactional
    public void deleteChannel(String currentUserEmail, Long companyId, Long channelId) {
        User currentUser = getUserByEmail(currentUserEmail);
        Long targetCompanyId = resolveTargetCompanyId(companyId);

        validateActiveAdminOrOwner(currentUser.getId(), targetCompanyId, "Chỉ quản trị viên hoặc chủ công ty mới có quyền xóa kênh kết nối");

        Channel channel = channelRepository.findByIdAndCompanyId(channelId, targetCompanyId)
                .orElseThrow(() -> new ResourceNotFoundException("Channel", "id", channelId));

        channelRepository.delete(channel);
    }

    private void validateHasKnowledgeBase(Long companyId) {
        long kbCount = knowledgeBaseRepository.countByCompanyId(companyId);
        if (kbCount <= 0) {
            throw new InvalidOperationException(
                    "Cần có ít nhất 1 Cơ sở tri thức (Knowledge Base) để bật Trợ lý AI. Vui lòng tạo Cơ sở tri thức trước."
            );
        }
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

    private void validateActiveCompanyMember(Long userId, Long companyId) {
        CompanyMember member = companyMemberRepository.findByIdUserIdAndIdCompanyId(userId, companyId)
                .orElseThrow(() -> new InvalidOperationException("Bạn không phải là thành viên của công ty này"));

        if (member.getStatus() != CompanyMemberStatus.ACTIVE) {
            throw new InvalidOperationException("Tài khoản của bạn không ở trạng thái hoạt động trong công ty này");
        }
    }

    private void validateActiveAdminOrOwner(Long userId, Long companyId, String actionErrorMessage) {
        CompanyMember member = companyMemberRepository.findByIdUserIdAndIdCompanyId(userId, companyId)
                .orElseThrow(() -> new InvalidOperationException("Bạn không phải là thành viên của công ty này"));

        if (member.getStatus() != CompanyMemberStatus.ACTIVE) {
            throw new InvalidOperationException("Tài khoản của bạn không ở trạng thái hoạt động trong công ty này");
        }

        if (member.getRole() != CompanyMemberRole.OWNER && member.getRole() != CompanyMemberRole.ADMIN) {
            throw new InvalidOperationException(actionErrorMessage);
        }
    }
}
