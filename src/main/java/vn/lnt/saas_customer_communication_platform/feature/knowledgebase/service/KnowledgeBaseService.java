package vn.lnt.saas_customer_communication_platform.feature.knowledgebase.service;

import org.springframework.data.domain.Pageable;
import vn.lnt.saas_customer_communication_platform.dto.PageResponse;
import vn.lnt.saas_customer_communication_platform.feature.knowledgebase.dto.CreateKnowledgeBaseRequest;
import vn.lnt.saas_customer_communication_platform.feature.knowledgebase.dto.KnowledgeBaseResponse;
import vn.lnt.saas_customer_communication_platform.feature.knowledgebase.dto.UpdateKnowledgeBaseRequest;

public interface KnowledgeBaseService {

    KnowledgeBaseResponse createKnowledgeBase(String currentUserEmail, CreateKnowledgeBaseRequest request);

    PageResponse<KnowledgeBaseResponse> getKnowledgeBasesPaged(String search, Pageable pageable);

    KnowledgeBaseResponse getKnowledgeBaseById(Long id);

    KnowledgeBaseResponse updateKnowledgeBase(String currentUserEmail, Long id, UpdateKnowledgeBaseRequest request);

    void deleteKnowledgeBase(String currentUserEmail, Long id);
}

