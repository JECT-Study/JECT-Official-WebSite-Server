package org.ject.support.admin.auth.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.ject.support.admin.auth.dto.AdminLoginRequest;
import org.ject.support.admin.auth.dto.AdminLoginResponse;
import org.ject.support.common.security.AuthPrincipal;
import org.springframework.web.bind.annotation.RequestBody;

@Tag(name = "Admin", description = "관리자 API")
public interface AdminAuthApiSpec {

    @Operation(
            summary = "관리자 로그인",
            description = "관리자 로그인을 시도합니다."
    )
    AdminLoginResponse loginAdmin(
            @RequestBody @Valid AdminLoginRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    );

    @Operation(summary = "현재 인증정보 조회", description = "현재 로그인한 백오피스 계정의 이름과 관리자 여부를 조회합니다.")
    AdminLoginResponse getAdminAuth(@AuthPrincipal Long applicantId);

    @Operation(
            summary = "관리자 로그아웃",
            description = "관리자가 로그아웃합니다."
    )
    void logoutAdmin(HttpServletResponse httpResponse);
}
