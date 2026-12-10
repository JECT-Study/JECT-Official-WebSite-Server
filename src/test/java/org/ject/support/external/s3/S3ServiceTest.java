package org.ject.support.external.s3;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.net.MalformedURLException;
import java.net.URI;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import org.ject.support.base.UnitTestSupport;
import org.ject.support.domain.file.dto.UploadFileRequest;
import org.ject.support.domain.file.dto.UploadFileResponse;
import org.ject.support.domain.file.exception.FileErrorCode;
import org.ject.support.domain.file.exception.FileException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.springframework.test.util.ReflectionTestUtils;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.PresignedPutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

class S3ServiceTest extends UnitTestSupport {

    private static final String CDN_DOMAIN = "https://test-ject-cdn.net";
    private static final int EXPIRE_MINUTES = 10;
    private static final String BUCKET = "test-bucket";

    @Mock
    PresignedPutObjectRequest presignedPutObjectRequest;

    Instant expirationTime;
    Long memberId;
    List<UploadFileRequest> requests;
    List<String> expectedPortfolioUploadUrls;

    @Mock
    private S3Presigner s3Presigner;

    @Mock
    private S3Client s3Client;

    @InjectMocks
    private S3Service s3Service;

    @BeforeEach
    void setUp() {
        requests = List.of(
                new UploadFileRequest("portfolio1.pdf", "application/pdf", 12345),
                new UploadFileRequest("portfolio2.pdf", "application/pdf", 12345));
        expirationTime = Instant.now().plusSeconds(60 * EXPIRE_MINUTES);
        memberId = 1L;
        expectedPortfolioUploadUrls =
                List.of(createExpectedUrl(memberId, "portfolio1.pdf"), createExpectedUrl(memberId, "portfolio2.pdf"));
        ReflectionTestUtils.setField(s3Service, "bucket", BUCKET);
        ReflectionTestUtils.setField(s3Service, "cloudfrontDomain", CDN_DOMAIN + "/");
    }

    @Test
    void 포트폴리오_업로드를_위한_presigned_url_생성() throws MalformedURLException {
        // given
        when(presignedPutObjectRequest.url()).thenReturn(URI.create(expectedPortfolioUploadUrls.get(0)).toURL());
        when(presignedPutObjectRequest.expiration()).thenReturn(expirationTime);
        when(s3Presigner.presignPutObject((PutObjectPresignRequest) any())).thenReturn(presignedPutObjectRequest);

        // when
        List<UploadFileResponse> result = s3Service.uploadPortfolios(1L, requests);

        // then
        assertThat(result).hasSize(2);

        UploadFileResponse firstResponse = result.get(0);
        assertThat(firstResponse.cdnUrl()).contains(requests.get(0).name());
        assertThat(firstResponse.presignedUrl()).isEqualTo(expectedPortfolioUploadUrls.get(0));
        assertThat(firstResponse.expiration())
                .isEqualTo(LocalDateTime.ofInstant(expirationTime, ZoneId.systemDefault()));

        UploadFileResponse secondResponse = result.get(1);
        assertThat(secondResponse.cdnUrl()).contains(requests.get(1).name());
    }

    @Test
    void 객체_키_생성() throws MalformedURLException {
        // given
        when(presignedPutObjectRequest.url()).thenReturn(URI.create(expectedPortfolioUploadUrls.get(0)).toURL());
        when(presignedPutObjectRequest.expiration()).thenReturn(expirationTime);
        when(s3Presigner.presignPutObject((PutObjectPresignRequest) any())).thenReturn(presignedPutObjectRequest);

        // when
        List<UploadFileResponse> result =
                s3Service.uploadPortfolios(memberId, requests);

        // then
        assertThat(result).hasSize(2);

        for (int i = 0; i < 2; i++) {
            UploadFileResponse firstResponse = result.get(i);
            assertThat(firstResponse.cdnUrl()).contains(memberId.toString());
            assertThat(firstResponse.cdnUrl()).contains("_");
        }
    }

    @Test
    void 유효하지_않은_확장자로_인한_포트폴리오_업로드_실패() {
        // given
        List<UploadFileRequest> invalidRequests = List.of(new UploadFileRequest("test.png", "image/png", 12345));

        // when, then
        assertThatThrownBy(() -> s3Service.uploadPortfolios(memberId, invalidRequests))
                .isInstanceOf(FileException.class);
    }


    @Test
    void 포트폴리오_최대_용량을_초과해_업로드_실패() {
        // given
        List<UploadFileRequest> invalidRequests = List.of(
                new UploadFileRequest("test1.pdf", "application/pdf", 53428800),
                new UploadFileRequest("test2.pdf", "application/pdf", 53428800)
        );

        // when, then
        assertThatThrownBy(() -> s3Service.uploadPortfolios(memberId, invalidRequests))
                .isInstanceOf(FileException.class);
    }

    @Test
    void 포트폴리오_파일_삭제() {
        // when
        s3Service.deletePortfolio(CDN_DOMAIN + "/1/portfolio1.pdf_uuid");

        // then
        verify(s3Client).deleteObject(DeleteObjectRequest.builder()
                .bucket(BUCKET)
                .key("1/portfolio1.pdf_uuid")
                .build());
    }

    @Test
    void CDN_도메인이_아닌_URL로_인한_포트폴리오_삭제_실패() {
        // when, then
        assertThatThrownBy(() -> s3Service.deletePortfolio("https://other-cdn.net/1/portfolio1.pdf_uuid"))
                .isInstanceOf(FileException.class)
                .hasFieldOrPropertyWithValue("errorCode", FileErrorCode.INVALID_FILE_URL);
        verifyNoInteractions(s3Client);
    }

    @Test
    void S3_오류로_인한_포트폴리오_삭제_실패() {
        // given
        when(s3Client.deleteObject(any(DeleteObjectRequest.class))).thenThrow(SdkClientException.create("timeout"));

        // when, then
        assertThatThrownBy(() -> s3Service.deletePortfolio(CDN_DOMAIN + "/1/portfolio1.pdf_uuid"))
                .isInstanceOf(FileException.class)
                .hasFieldOrPropertyWithValue("errorCode", FileErrorCode.FILE_DELETE_FAILURE);
    }

    @Test
    void 본인_포트폴리오는_소유로_판단() {
        // when, then
        assertThat(s3Service.isUploadedBy(1L, CDN_DOMAIN + "/1/portfolio1.pdf_uuid")).isTrue();
    }

    @Test
    void 다른_지원자_포트폴리오는_소유가_아님() {
        // when, then
        assertThat(s3Service.isUploadedBy(1L, CDN_DOMAIN + "/11/portfolio1.pdf_uuid")).isFalse();
    }

    @Test
    void CDN_도메인이_아니면_소유가_아님() {
        // when, then
        assertThat(s3Service.isUploadedBy(1L, "https://other-cdn.net/1/portfolio1.pdf_uuid")).isFalse();
    }

    private String createExpectedUrl(Long memberId, String fileName) {
        return String.format("%s/%d/%s", CDN_DOMAIN, memberId, fileName);
    }
}