package vn.lnt.saas_customer_communication_platform.feature.conversation.controller;

import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import vn.lnt.saas_customer_communication_platform.dto.ApiResponse;
import vn.lnt.saas_customer_communication_platform.dto.PageResponse;
import vn.lnt.saas_customer_communication_platform.feature.conversation.dto.AssignConversationRequest;
import vn.lnt.saas_customer_communication_platform.feature.conversation.dto.ConversationMessageResponse;
import vn.lnt.saas_customer_communication_platform.feature.conversation.dto.ConversationResponse;
import vn.lnt.saas_customer_communication_platform.feature.conversation.dto.RestoreConversationResponse;
import vn.lnt.saas_customer_communication_platform.feature.conversation.dto.SendConversationMessageRequest;
import vn.lnt.saas_customer_communication_platform.feature.conversation.dto.UpdateConversationStatusRequest;
import vn.lnt.saas_customer_communication_platform.feature.conversation.dto.UpdateHandlingModeRequest;
import vn.lnt.saas_customer_communication_platform.feature.conversation.entity.ConversationStatus;
import vn.lnt.saas_customer_communication_platform.feature.conversation.service.ConversationService;

import java.util.List;

@RestController
@RequestMapping("/api/v1/conversations")
public class ConversationController {

    private final ConversationService conversationService;

    public ConversationController(ConversationService conversationService) {
        this.conversationService = conversationService;
    }

    @GetMapping("/paged")
    public ResponseEntity<ApiResponse<PageResponse<ConversationResponse>>> getConversationsPaged(
            @RequestParam(required = false) ConversationStatus status,
            @PageableDefault(size = 20, sort = "updatedAt", direction = Sort.Direction.DESC) Pageable pageable) {
        PageResponse<ConversationResponse> response = conversationService.getConversationsPaged(
                status, pageable);
        return ResponseEntity.ok(ApiResponse.success("Lấy danh sách cuộc hội thoại thành công", response));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<ConversationResponse>> getConversationById(
            @PathVariable Long id) {
        ConversationResponse response = conversationService.getConversationById(id);
        return ResponseEntity.ok(ApiResponse.success("Lấy thông tin cuộc hội thoại thành công", response));
    }

    @PostMapping("/{id}/restore")
    public ResponseEntity<ApiResponse<RestoreConversationResponse>> restoreConversation(
            @PathVariable Long id) {
        RestoreConversationResponse response = conversationService.restoreConversationById(id);
        return ResponseEntity.ok(ApiResponse.success("Khôi phục cuộc hội thoại thành công", response));
    }

    @GetMapping("/{id}/messages")
    public ResponseEntity<ApiResponse<List<ConversationMessageResponse>>> getConversationMessages(
            @PathVariable Long id) {
        List<ConversationMessageResponse> response = conversationService.getMessagesByConversationId(id);
        return ResponseEntity.ok(ApiResponse.success("Lấy danh sách tin nhắn thành công", response));
    }

    @PostMapping("/{id}/messages")
    public ResponseEntity<ApiResponse<ConversationMessageResponse>> sendStaffMessage(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id,
            @Valid @RequestBody SendConversationMessageRequest request) {
        String currentUserEmail = jwt != null ? jwt.getSubject() : null;
        ConversationMessageResponse response = conversationService.sendStaffMessage(currentUserEmail, id, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created("Gửi tin nhắn trả lời thành công", response));
    }

    @PostMapping("/{id}/assign")
    public ResponseEntity<ApiResponse<ConversationResponse>> assignStaff(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id,
            @RequestBody(required = false) AssignConversationRequest request) {
        String currentUserEmail = jwt != null ? jwt.getSubject() : null;
        Long assigneeId = request != null ? request.getAssigneeId() : null;
        ConversationResponse response = conversationService.assignStaff(currentUserEmail, id, assigneeId);
        return ResponseEntity.ok(ApiResponse.success("Gán nhân viên phụ trách cuộc hội thoại thành công", response));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<ApiResponse<ConversationResponse>> updateConversationStatus(
            @PathVariable Long id,
            @Valid @RequestBody UpdateConversationStatusRequest request) {
        ConversationResponse response = conversationService.updateConversationStatus(
                id, request.getStatus());
        return ResponseEntity.ok(ApiResponse.success("Cập nhật trạng thái cuộc hội thoại thành công", response));
    }

    @PatchMapping("/{id}/handling-mode")
    public ResponseEntity<ApiResponse<ConversationResponse>> updateHandlingMode(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id,
            @Valid @RequestBody UpdateHandlingModeRequest request) {
        String currentUserEmail = jwt != null ? jwt.getSubject() : null;
        ConversationResponse response = conversationService.updateHandlingMode(
                currentUserEmail, id, request.getHandlingMode());
        return ResponseEntity.ok(ApiResponse.success("Cập nhật chế độ xử lý cuộc hội thoại thành công", response));
    }
}
