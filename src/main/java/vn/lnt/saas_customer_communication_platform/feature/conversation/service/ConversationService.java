package vn.lnt.saas_customer_communication_platform.feature.conversation.service;

import org.springframework.data.domain.Pageable;
import vn.lnt.saas_customer_communication_platform.dto.PageResponse;
import vn.lnt.saas_customer_communication_platform.feature.channel.entity.Channel;
import vn.lnt.saas_customer_communication_platform.feature.conversation.dto.ConversationMessageResponse;
import vn.lnt.saas_customer_communication_platform.feature.conversation.dto.ConversationResolutionResult;
import vn.lnt.saas_customer_communication_platform.feature.conversation.dto.ConversationResponse;
import vn.lnt.saas_customer_communication_platform.feature.conversation.dto.RestoreConversationResponse;
import vn.lnt.saas_customer_communication_platform.feature.conversation.dto.SendConversationMessageRequest;
import vn.lnt.saas_customer_communication_platform.feature.conversation.entity.ConversationStatus;
import vn.lnt.saas_customer_communication_platform.feature.conversation.entity.HandlingMode;
import vn.lnt.saas_customer_communication_platform.feature.conversation.entity.Visitor;

import java.util.List;

public interface ConversationService {

    /**
     * Tìm Conversation đang hoạt động (OPEN) của Visitor trên Channel,
     * nếu chưa có hoặc đã đóng/giải quyết thì tạo mới Conversation.
     */
    ConversationResolutionResult getOrCreateActiveConversation(Channel channel, Visitor visitor);

    /**
     * Khôi phục cuộc hội thoại gần nhất của Visitor trên Channel kèm lịch sử tin nhắn.
     */
    RestoreConversationResponse restoreVisitorConversation(Channel channel, Visitor visitor);

    /**
     * Khách hàng (Visitor) gửi tin nhắn vào cuộc hội thoại trên Channel.
     * Nếu cuộc hội thoại đang RESOLVED thì tự động mở lại thành OPEN; nếu chưa có hoặc đã CLOSED thì tạo mới.
     */
    ConversationMessageResponse sendVisitorMessage(Channel channel, Visitor visitor, String content, String messageType);

    /**
     * Mở lại (Restore/Reopen) một cuộc hội thoại theo ID về trạng thái OPEN kèm lịch sử tin nhắn (dành cho Agent).
     */
    RestoreConversationResponse restoreConversationById(Long conversationId);

    /**
     * Lấy danh sách lịch sử tin nhắn của một Conversation (dành cho thành viên công ty).
     */
    List<ConversationMessageResponse> getMessagesByConversationId(Long conversationId);

    /**
     * Gán nhân viên (Staff) phụ trách cuộc hội thoại.
     * Nếu assigneeId = null thì tự động gán cho nhân viên đang đăng nhập (Self-assign).
     */
    ConversationResponse assignStaff(String currentUserEmail, Long conversationId, Long assigneeId);

    /**
     * Nhân viên (Staff) gửi tin nhắn trả lời khách hàng trong cuộc hội thoại.
     */
    ConversationMessageResponse sendStaffMessage(String currentUserEmail, Long conversationId,
                                                 SendConversationMessageRequest request);

    /**
     * Cập nhật trạng thái cuộc hội thoại (OPEN, PENDING, RESOLVED, CLOSED).
     */
    ConversationResponse updateConversationStatus(Long conversationId, ConversationStatus status);

    /**
     * Chuyển đổi chế độ xử lý cuộc hội thoại giữa AI và HUMAN (Human Handoff / Return to AI).
     */
    ConversationResponse updateHandlingMode(String currentUserEmail,
                                            Long conversationId, HandlingMode handlingMode);

    /**
     * Lấy chi tiết Conversation theo ID (cô lập theo companyId).
     */
    ConversationResponse getConversationById(Long conversationId);

    /**
     * Lấy danh sách Conversation của công ty có phân trang và lọc theo trạng thái.
     */
    PageResponse<ConversationResponse> getConversationsPaged(ConversationStatus status, Pageable pageable);
}

