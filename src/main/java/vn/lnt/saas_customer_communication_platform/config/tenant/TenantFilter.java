package vn.lnt.saas_customer_communication_platform.config.tenant;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import vn.lnt.saas_customer_communication_platform.feature.auth.entity.User;
import vn.lnt.saas_customer_communication_platform.feature.auth.entity.UserRole;
import vn.lnt.saas_customer_communication_platform.feature.auth.repository.UserRepository;
import vn.lnt.saas_customer_communication_platform.feature.company.entity.CompanyStatus;
import vn.lnt.saas_customer_communication_platform.feature.company.security.CompanySecurityEvaluator;

import java.io.IOException;

@Component
public class TenantFilter extends OncePerRequestFilter {

    private final UserRepository userRepository;
    private final CompanySecurityEvaluator companySecurityEvaluator;

    public TenantFilter(UserRepository userRepository, CompanySecurityEvaluator companySecurityEvaluator) {
        this.userRepository = userRepository;
        this.companySecurityEvaluator = companySecurityEvaluator;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        try {
            String path = request.getRequestURI();

            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.getPrincipal() instanceof Jwt jwt) {
                String email = jwt.getSubject();
                if (email != null) {
                    User user = userRepository.findByEmail(email).orElse(null);
                    if (user != null) {
                        boolean isSuperAdmin = user.getRole() == UserRole.ROLE_SUPER_ADMIN;

                        if (!isSuperAdmin && user.getCurrentCompanyId() != null) {
                            Long companyId = user.getCurrentCompanyId();
                            CompanyStatus companyStatus = companySecurityEvaluator.getCompanyStatus(companyId);

                            if (companyStatus == CompanyStatus.SUSPENDED) {
                                boolean isAllowedEndpoint = path.startsWith("/api/v1/auth")
                                        || path.equals("/api/v1/companies")
                                        || path.matches("/api/v1/companies/\\d+/switch")
                                        || path.startsWith("/api/v1/public");

                                if (!isAllowedEndpoint) {
                                    response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                                    response.setContentType("application/json;charset=UTF-8");
                                    response.getWriter().write(
                                            "{\"statusCode\":403,\"message\":\"Doanh nghiệp của bạn đang bị tạm khóa bởi Quản trị viên hệ thống. Vui lòng liên hệ ban quản trị để được hỗ trợ.\",\"data\":null}");
                                    return;
                                }
                            } else if (companyStatus == CompanyStatus.INACTIVE) {
                                boolean isCompanySettingsEndpoint = path.equals("/api/v1/companies/current")
                                        && ("GET".equalsIgnoreCase(request.getMethod())
                                                || "PUT".equalsIgnoreCase(request.getMethod()));
                                boolean isAllowedEndpoint = path.startsWith("/api/v1/auth")
                                        || path.equals("/api/v1/companies")
                                        || path.matches("/api/v1/companies/\\d+/switch")
                                        || path.startsWith("/api/v1/public")
                                        || isCompanySettingsEndpoint;

                                if (!isAllowedEndpoint) {
                                    response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                                    response.setContentType("application/json;charset=UTF-8");
                                    response.getWriter().write(
                                            "{\"statusCode\":403,\"message\":\"Doanh nghiệp của bạn hiện đang tạm ngưng hoạt động (INACTIVE). Chủ sở hữu hoặc Quản trị viên có thể vào mục Cài đặt công ty để kích hoạt lại.\",\"data\":null}");
                                    return;
                                }

                                if (isCompanySettingsEndpoint
                                        && companySecurityEvaluator.isActiveMember(user.getId(), companyId)) {
                                    TenantContext.setTenantId(companyId);
                                }
                            } else if (companyStatus == CompanyStatus.ACTIVE) {
                                if (companySecurityEvaluator.isActiveMember(user.getId(), companyId)) {
                                    TenantContext.setTenantId(companyId);
                                }
                            }
                        }
                    }
                }
            }

            filterChain.doFilter(request, response);
        } finally {
            TenantContext.clear();
        }
    }
}
