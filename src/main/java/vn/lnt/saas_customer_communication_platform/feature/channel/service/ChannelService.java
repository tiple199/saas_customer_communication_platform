package vn.lnt.saas_customer_communication_platform.feature.channel.service;

import org.springframework.data.domain.Pageable;
import vn.lnt.saas_customer_communication_platform.dto.PageResponse;
import vn.lnt.saas_customer_communication_platform.feature.channel.dto.ChannelResponse;
import vn.lnt.saas_customer_communication_platform.feature.channel.dto.CreateChannelRequest;
import vn.lnt.saas_customer_communication_platform.feature.channel.dto.UpdateChannelRequest;

import java.util.List;

public interface ChannelService {

    ChannelResponse createChannel(String currentUserEmail, CreateChannelRequest request);

    List<ChannelResponse> getChannels(String currentUserEmail);

    PageResponse<ChannelResponse> getChannelsPaged(String currentUserEmail, Pageable pageable);

    ChannelResponse getChannelById(String currentUserEmail, Long channelId);

    ChannelResponse getChannelByKey(String currentUserEmail, String channelKey);

    ChannelResponse updateChannel(String currentUserEmail, Long channelId, UpdateChannelRequest request);

    ChannelResponse updateChannelAi(String currentUserEmail, Long channelId, boolean enabled);

    ChannelResponse regenerateChannelKey(String currentUserEmail, Long channelId);

    void deleteChannel(String currentUserEmail, Long channelId);
}
