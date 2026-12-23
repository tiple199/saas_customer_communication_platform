package vn.lnt.saas_customer_communication_platform.feature.chatroom.dto;

import java.util.List;

public class CreateChatRoomRequest {

    private String name;

    private List<Long> memberUserIds;

    public CreateChatRoomRequest() {
    }

    public CreateChatRoomRequest(String name, List<Long> memberUserIds) {
        this.name = name;
        this.memberUserIds = memberUserIds;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public List<Long> getMemberUserIds() {
        return memberUserIds;
    }

    public void setMemberUserIds(List<Long> memberUserIds) {
        this.memberUserIds = memberUserIds;
    }
}
