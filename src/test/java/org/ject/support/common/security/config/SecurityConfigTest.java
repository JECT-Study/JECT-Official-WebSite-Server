package org.ject.support.common.security.config;

import io.jsonwebtoken.Jwts;
import jakarta.servlet.http.Cookie;
import java.util.Date;
import java.util.UUID;
import org.ject.support.common.security.jwt.JwtTokenProvider;
import org.ject.support.domain.applicant.entity.Applicant;
import org.ject.support.domain.applicant.repository.ApplicantRepository;
import org.ject.support.domain.member.Role;
import org.ject.support.domain.member.MemberStatus;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.transaction.annotation.Transactional;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;

import org.ject.support.testconfig.ApplicationPeriodTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.access.hierarchicalroles.RoleHierarchy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {"spring.data.redis.repositories.enabled=false"})
class SecurityConfigTest extends ApplicationPeriodTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private RoleHierarchy roleHierarchy;

    @Autowired
    private ApplicantRepository applicantRepository;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"ADMIN", "OPERATIONS", "SUPPORTER"})
    @Transactional
    void 백오피스_계정은_토큰_재발급_없이_현재_인증정보를_조회한다(Role role) throws Exception {
        // given
        Applicant applicant = createBackofficeApplicant(role);
        String token = createAccessToken(applicant);

        // when & then
        mockMvc.perform(get("/admin-auth/me").cookie(new Cookie("accessToken", token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("현재계정"))
                .andExpect(jsonPath("$.data.isAdmin").value(role == Role.ADMIN))
                .andExpect(header().doesNotExist("Set-Cookie"));
    }

    @Test
    @Transactional
    void 토큰_발급_후_변경된_이름과_권한을_응답한다() throws Exception {
        // given
        Applicant applicant = createBackofficeApplicant(Role.ADMIN);
        String token = createAccessToken(applicant);
        applicant.edit(applicant.toEditor().name("변경계정").role(Role.OPERATIONS).build());
        applicantRepository.flush();

        // when & then
        mockMvc.perform(get("/admin-auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("변경계정"))
                .andExpect(jsonPath("$.data.isAdmin").value(false));
    }

    @Test
    void 토큰이_없으면_현재_인증정보를_조회할_수_없다() throws Exception {
        mockMvc.perform(get("/admin-auth/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void 만료된_토큰으로_현재_인증정보를_조회할_수_없다() throws Exception {
        // given
        String token = Jwts.builder().setSubject("expired@ject.kr")
                .claim("applicantId", 1L).claim("role", "ROLE_ADMIN")
                .setExpiration(new Date(System.currentTimeMillis() - 60000))
                .signWith(jwtTokenProvider.getSecretKey()).compact();

        // when & then
        mockMvc.perform(get("/admin-auth/me").cookie(new Cookie("accessToken", token)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @Transactional
    void 백오피스_외_권한은_현재_인증정보를_조회할_수_없다() throws Exception {
        // given
        Applicant applicant = createBackofficeApplicant(Role.APPLY);

        // when & then
        mockMvc.perform(get("/admin-auth/me").header("Authorization", "Bearer " + createAccessToken(applicant)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @Transactional
    void 비활성화된_계정은_기존_토큰으로_인증정보를_조회할_수_없다() throws Exception {
        // given
        Applicant applicant = createBackofficeApplicant(Role.ADMIN);
        String token = createAccessToken(applicant);
        applicant.edit(applicant.toEditor().status(MemberStatus.LOCKED).build());
        applicantRepository.flush();

        // when & then
        mockMvc.perform(get("/admin-auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value("ADMIN-5"));
    }

    @Test
    @Transactional
    void 삭제된_계정은_기존_토큰으로_인증정보를_조회할_수_없다() throws Exception {
        // given
        Applicant applicant = createBackofficeApplicant(Role.ADMIN);
        String token = createAccessToken(applicant);
        applicantRepository.delete(applicant);
        applicantRepository.flush();

        // when & then
        mockMvc.perform(get("/admin-auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value("ADMIN-1"));
    }

    @Test
    @Transactional
    void 백오피스_권한이_해제된_계정은_기존_토큰으로_인증정보를_조회할_수_없다() throws Exception {
        // given
        Applicant applicant = createBackofficeApplicant(Role.ADMIN);
        String token = createAccessToken(applicant);
        applicant.edit(applicant.toEditor().role(Role.APPLY).build());
        applicantRepository.flush();

        // when & then
        mockMvc.perform(get("/admin-auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value("ADMIN-1"));
    }

    private Applicant createBackofficeApplicant(Role role) {
        return applicantRepository.saveAndFlush(Applicant.builder()
                .email("auth-" + UUID.randomUUID().toString().substring(0, 8) + "@ject.kr")
                .name("현재계정").role(role).build());
    }

    private String createAccessToken(Applicant applicant) {
        return jwtTokenProvider.createAccessToken(jwtTokenProvider.createAuthenticationByApplicant(applicant), applicant.getId());
    }

    @Test
    @DisplayName("RoleHierarchy가 올바르게 설정되었는지 확인")
    void roleHierarchy_ShouldBeConfiguredCorrectly() {
        // given
        SimpleGrantedAuthority tempAuthority = new SimpleGrantedAuthority("ROLE_APPLY");
        SimpleGrantedAuthority userAuthority = new SimpleGrantedAuthority("ROLE_SEMESTER");
        SimpleGrantedAuthority adminAuthority = new SimpleGrantedAuthority("ROLE_ADMIN");
        SimpleGrantedAuthority operationsAuthority = new SimpleGrantedAuthority("ROLE_OPERATIONS");
        SimpleGrantedAuthority supporterAuthority = new SimpleGrantedAuthority("ROLE_SUPPORTER");
        SimpleGrantedAuthority verificationAuthority = new SimpleGrantedAuthority("ROLE_VERIFICATION");

        // when & then
        // ADMIN > SEMESTER > APPLY > VERIFICATION 계층 구조 확인
        List<String> adminAuthorities = roleHierarchy.getReachableGrantedAuthorities(
                java.util.Collections.singleton(adminAuthority))
                .stream()
                .map(GrantedAuthority::getAuthority)
                .toList();
        
        assertThat(adminAuthorities).contains(
                adminAuthority.getAuthority(),
                userAuthority.getAuthority(),
                tempAuthority.getAuthority(),
                verificationAuthority.getAuthority());

        // OPERATIONS > SEMESTER > APPLY > VERIFICATION 계층 구조 확인
        List<String> operationsAuthorities = roleHierarchy.getReachableGrantedAuthorities(
                java.util.Collections.singleton(operationsAuthority))
                .stream()
                .map(GrantedAuthority::getAuthority)
                .toList();

        assertThat(operationsAuthorities).contains(
                operationsAuthority.getAuthority(),
                userAuthority.getAuthority(),
                tempAuthority.getAuthority(),
                verificationAuthority.getAuthority()
        );

        // SUPPORTER > SEMESTER > APPLY > VERIFICATION 계층 구조 확인
        List<String> supporterAuthorities = roleHierarchy.getReachableGrantedAuthorities(
                java.util.Collections.singleton(supporterAuthority))
                .stream()
                .map(GrantedAuthority::getAuthority)
                .toList();

        assertThat(supporterAuthorities).contains(
                supporterAuthority.getAuthority(),
                userAuthority.getAuthority(),
                tempAuthority.getAuthority(),
                verificationAuthority.getAuthority()
        );

        // SEMESTER > APPLY 계층 구조 확인
        List<String> userAuthorities = roleHierarchy.getReachableGrantedAuthorities(
                java.util.Collections.singleton(userAuthority))
                .stream()
                .map(GrantedAuthority::getAuthority)
                .toList();
                
        assertThat(userAuthorities)
                .contains(userAuthority.getAuthority(), tempAuthority.getAuthority(), verificationAuthority.getAuthority())
                .doesNotContain(adminAuthority.getAuthority(), operationsAuthority.getAuthority(), supporterAuthority.getAuthority());

        // APPLY > VERIFICATION 계층 구조 확인
        List<String> tempAuthorities = roleHierarchy.getReachableGrantedAuthorities(
                java.util.Collections.singleton(tempAuthority))
                .stream()
                .map(GrantedAuthority::getAuthority)
                .toList();
                
        assertThat(tempAuthorities)
                .contains(tempAuthority.getAuthority(), verificationAuthority.getAuthority())
                .doesNotContain(
                        adminAuthority.getAuthority(),
                        operationsAuthority.getAuthority(),
                        supporterAuthority.getAuthority(),
                        userAuthority.getAuthority()
                );
    }

    @Test
    @DisplayName("permitAll 설정이 적용된 경로는 인증 없이 접근 가능해야 함")
    void permitAll_ShouldAllowAccessWithoutAuthentication() throws Exception {
        // 인증 없이 접근 가능한지 확인 (SecurityConfig에서 .anyRequest().permitAll() 설정)
        mockMvc.perform(get("/any-path"))
                .andExpect(status().isNotFound()); // 404는 경로가 없어서이지, 인증 실패(401, 403)가 아님
    }
}
