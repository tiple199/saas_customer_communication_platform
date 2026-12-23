package vn.lnt.saas_customer_communication_platform.feature.knowledgebase.service;

import org.springframework.core.io.Resource;
import org.springframework.data.domain.Pageable;
import org.springframework.web.multipart.MultipartFile;
import vn.lnt.saas_customer_communication_platform.dto.PageResponse;
import vn.lnt.saas_customer_communication_platform.feature.knowledgebase.dto.DocumentChunkSearchResult;
import vn.lnt.saas_customer_communication_platform.feature.knowledgebase.dto.DocumentPreviewResponse;
import vn.lnt.saas_customer_communication_platform.feature.knowledgebase.dto.DocumentResponse;

import java.util.List;

public interface DocumentService {

    DocumentResponse uploadDocument(String currentUserEmail, Long knowledgeBaseId, MultipartFile file);

    PageResponse<DocumentResponse> getDocumentsByKnowledgeBase(Long knowledgeBaseId, String search, Pageable pageable);

    DocumentResponse getDocumentById(Long id);

    DocumentResponse processDocument(String currentUserEmail, Long id);

    List<DocumentChunkSearchResult> retrieveSimilarChunksByCompany(Long companyId, Long knowledgeBaseId,
                                                                   String query, int topK, double minScore);

    DocumentPreviewResponse getDocumentPreview(Long id);

    Resource downloadDocument(Long id);

    void deleteDocument(String currentUserEmail, Long id);

    void deleteDocumentsBatch(String currentUserEmail, List<Long> documentIds);
}

