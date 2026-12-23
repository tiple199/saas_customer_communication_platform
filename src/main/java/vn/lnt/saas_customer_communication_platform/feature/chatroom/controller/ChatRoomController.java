package vn.lnt.saas_customer_communication_platform.feature.chatroom.controller;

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
import vn.lnt.saas_customer_communication_platform.feature.chatroom.dto.*;
import vn.lnt.saas_customer_communication_platform.feature.chatroom.service.ChatRoomService;

import java.util.List;

@RestController
@RequestMapping("/api/v1/chat-rooms")
public class ChatRoomController {

    private final ChatRoomService chatRoomService;

    public ChatRoomController(ChatRoomService chatRoomService) {
        this.chatRoomService = chatRoomService;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<ChatRoomResponse>> createChatRoom(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CreateChatRoomRequest request) {
        String currentUserEmail = jwt != null ? jwt.getSubject() : null;
        ChatRoomResponse response = chatRoomService.createChatRoom(currentUserEmail, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created("Tạo phòng chat thành công", response));
    }

    @PostMapping("/direct/{targetUserId}")
    public ResponseEntity<ApiResponse<ChatRoomResponse>> getOrCreateDirectRoom(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long targetUserId) {
        String currentUserEmail = jwt != null ? jwt.getSubject() : null;
        ChatRoomResponse response = chatRoomService.getOrCreateDirectRoom(currentUserEmail, targetUserId);
        return ResponseEntity.ok(ApiResponse.success("Lấy phòng chat 1-1 thành công", response));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<ChatRoomResponse>>> getMyChatRooms(
            @AuthenticationPrincipal Jwt jwt) {
        String currentUserEmail = jwt != null ? jwt.getSubject() : null;
        List<ChatRoomResponse> response = chatRoomService.getMyChatRooms(currentUserEmail);
        return ResponseEntity.ok(ApiResponse.success("Lấy danh sách phòng chat thành công", response));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<ChatRoomResponse>> getChatRoomById(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id) {
        String currentUserEmail = jwt != null ? jwt.getSubject() : null;
        ChatRoomResponse response = chatRoomService.getChatRoomById(currentUserEmail, id);
        return ResponseEntity.ok(ApiResponse.success("Lấy thông tin phòng chat thành công", response));
    }

    @GetMapping("/{id}/members")
    public ResponseEntity<ApiResponse<List<ChatRoomMemberResponse>>> getChatRoomMembers(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id) {
        String currentUserEmail = jwt != null ? jwt.getSubject() : null;
        List<ChatRoomMemberResponse> response = chatRoomService.getChatRoomMembers(currentUserEmail, id);
        return ResponseEntity.ok(ApiResponse.success("Lấy danh sách thành viên phòng chat thành công", response));
    }

    @PostMapping("/{id}/members")
    public ResponseEntity<ApiResponse<Void>> addMembers(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id,
            @Valid @RequestBody AddChatRoomMemberRequest request) {
        String currentUserEmail = jwt != null ? jwt.getSubject() : null;
        chatRoomService.addMembers(currentUserEmail, id, request);
        return ResponseEntity.ok(ApiResponse.success("Thêm thành viên vào nhóm thành công", null));
    }

    @DeleteMapping("/{id}/members/{targetUserId}")
    public ResponseEntity<ApiResponse<Void>> removeMember(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id,
            @PathVariable Long targetUserId) {
        String currentUserEmail = jwt != null ? jwt.getSubject() : null;
        chatRoomService.removeMember(currentUserEmail, id, targetUserId);
        return ResponseEntity.ok(ApiResponse.success("Xóa thành viên khỏi nhóm chat thành công", null));
    }

    @PostMapping("/{id}/messages")
    public ResponseEntity<ApiResponse<InternalMessageResponse>> sendMessage(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id,
            @Valid @RequestBody SendMessageRequest request) {
        String currentUserEmail = jwt != null ? jwt.getSubject() : null;
        InternalMessageResponse response = chatRoomService.sendMessage(currentUserEmail, id, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created("Gửi tin nhắn thành công", response));
    }

    @GetMapping("/{id}/messages")
    public ResponseEntity<ApiResponse<PageResponse<InternalMessageResponse>>> getChatRoomMessages(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        String currentUserEmail = jwt != null ? jwt.getSubject() : null;
        PageResponse<InternalMessageResponse> response = chatRoomService.getChatRoomMessages(currentUserEmail, id, pageable);
        return ResponseEntity.ok(ApiResponse.success("Lấy danh sách tin nhắn thành công", response));
    }

    @PostMapping("/{id}/read")
    public ResponseEntity<ApiResponse<Void>> markAsRead(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id,
            @RequestParam(required = false) Long messageId) {
        String currentUserEmail = jwt != null ? jwt.getSubject() : null;
        chatRoomService.markAsRead(currentUserEmail, id, messageId);
        return ResponseEntity.ok(ApiResponse.success("Đánh dấu đã đọc thành công", null));
    }
}

