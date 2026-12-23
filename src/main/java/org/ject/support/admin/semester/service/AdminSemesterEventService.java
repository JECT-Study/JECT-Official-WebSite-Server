package org.ject.support.admin.semester.service;

import static org.ject.support.domain.recruit.exception.SemesterErrorCode.DUPLICATED_SEMESTER_EVENT_ID;
import static org.ject.support.domain.recruit.exception.SemesterErrorCode.EXCEEDED_SEMESTER_EVENT_LIMIT;
import static org.ject.support.domain.recruit.exception.SemesterErrorCode.NOT_FOUND_SEMESTER;
import static org.ject.support.domain.recruit.exception.SemesterErrorCode.NOT_FOUND_SEMESTER_EVENT;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Stream;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.ject.support.admin.semester.dto.CreateSemesterEventRequest;
import org.ject.support.admin.semester.dto.EditSemesterEventsRequest;
import org.ject.support.admin.semester.dto.SemesterEventsResponse;
import org.ject.support.admin.semester.dto.UpdateSemesterEventRequest;
import org.ject.support.domain.recruit.domain.SemesterEvent;
import org.ject.support.domain.recruit.domain.SemesterEventType;
import org.ject.support.domain.recruit.exception.SemesterException;
import org.ject.support.domain.recruit.repository.SemesterEventRepository;
import org.ject.support.domain.recruit.repository.SemesterRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AdminSemesterEventService {

    private static final int MAX_EVENT_COUNT_PER_TYPE = 10;

    private final SemesterRepository semesterRepository;
    private final SemesterEventRepository semesterEventRepository;

    // 선택한 기수의 행사 목록 조회
    @Transactional(readOnly = true)
    public SemesterEventsResponse getEvents(Long semesterId, SemesterEventType type) {
        validateSemester(semesterId);

        List<SemesterEvent> events =
                semesterEventRepository.findAllBySemesterIdAndTypeOrderByIdAsc(semesterId, type);
        return SemesterEventsResponse.from(type, events);
    }

    // 기수별 행사 추가, 수정과 삭제를 한 트랜잭션으로 처리
    @Transactional
    public void editEvents(Long semesterId, EditSemesterEventsRequest request) {
        List<CreateSemesterEventRequest> created = request.createdOrEmpty();
        List<UpdateSemesterEventRequest> updated = request.updatedOrEmpty();
        List<Long> deleted = request.deletedOrEmpty();

        // 기수 및 수정과 삭제 대상의 중복과 범위 검증
        validateSemester(semesterId);
        List<Long> eventIds = Stream.concat(updated.stream().map(UpdateSemesterEventRequest::id), deleted.stream())
                .toList();
        if (eventIds.stream().distinct().count() != eventIds.size()) {
            throw new SemesterException(DUPLICATED_SEMESTER_EVENT_ID);
        }
        Map<Long, SemesterEvent> eventsById = getEventsForEdit(semesterId, request.type(), eventIds);
        validateEventLimit(semesterId, request.type(), created.size(), deleted.size());

        // 기존 행사 소프트 삭제
        semesterEventRepository.deleteAll(deleted.stream().map(eventsById::get).toList());

        // 신규 행사 생성 및 저장
        List<SemesterEvent> createdEvents = created
                .stream()
                .map(createRequest ->
                        SemesterEvent.create(semesterId, request.type(), createRequest.name()))
                .toList();

        semesterEventRepository.saveAll(createdEvents);

        // 기존 행사 이름 변경
        updated.forEach(updateRequest ->
                eventsById.get(updateRequest.id()).updateName(updateRequest.name()));

    }

    // 선택한 기수의 행사 삭제
    @Transactional
    public void deleteEvent(Long semesterId, Long semesterEventId) {
        validateSemester(semesterId);

        SemesterEvent semesterEvent = semesterEventRepository.findByIdAndSemesterId(semesterEventId, semesterId)
                .orElseThrow(() -> new SemesterException(NOT_FOUND_SEMESTER_EVENT));

        semesterEventRepository.delete(semesterEvent);
    }

    // 존재하는 기수인지 검증
    private void validateSemester(Long semesterId) {
        if (!semesterRepository.existsById(semesterId)) {
            throw new SemesterException(NOT_FOUND_SEMESTER);
        }
    }

    // 요청한 기수와 유형에 속한 수정 및 삭제 대상 일괄 조회
    private Map<Long, SemesterEvent> getEventsForEdit(Long semesterId, SemesterEventType type, List<Long> eventIds) {
        if (eventIds.isEmpty()) {
            return Map.of();
        }

        List<SemesterEvent> events = semesterEventRepository
                .findAllByIdInAndSemesterIdAndType(eventIds, semesterId, type);

        if (events.size() != eventIds.size()) {
            throw new SemesterException(NOT_FOUND_SEMESTER_EVENT);
        }

        return events.stream()
                .collect(Collectors.toMap(SemesterEvent::getId, Function.identity()));
    }

    // 기수와 행사 타입별 최대 등록 개수 검증
    private void validateEventLimit(Long semesterId, SemesterEventType type, int createdCount, int deletedCount) {
        if (createdCount == 0) {
            return;
        }

        long currentCount = semesterEventRepository.countBySemesterIdAndType(semesterId, type);

        if (currentCount - deletedCount + createdCount > MAX_EVENT_COUNT_PER_TYPE) {
            throw new SemesterException(EXCEEDED_SEMESTER_EVENT_LIMIT);
        }
    }
}
