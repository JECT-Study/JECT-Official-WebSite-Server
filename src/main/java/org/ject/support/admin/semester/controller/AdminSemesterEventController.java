package org.ject.support.admin.semester.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.ject.support.admin.semester.dto.EditSemesterEventsRequest;
import org.ject.support.admin.semester.dto.SemesterEventsResponse;
import org.ject.support.admin.semester.service.AdminSemesterEventService;
import org.ject.support.domain.recruit.domain.SemesterEventType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/admin/semesters/{semesterId}/events")
public class AdminSemesterEventController implements AdminSemesterEventApiSpec {

    private final AdminSemesterEventService adminSemesterEventService;

    // 선택한 기수의 행사 목록 조회
    @Override
    @GetMapping
    public SemesterEventsResponse getEvents(
            @PathVariable Long semesterId,
            @RequestParam SemesterEventType type
    ) {
        return adminSemesterEventService.getEvents(semesterId, type);
    }

    // 선택한 기수의 행사 추가, 이름 수정 및 삭제
    @Override
    @PostMapping
    public void editEvents(
            @PathVariable Long semesterId,
            @RequestBody @Valid EditSemesterEventsRequest request
    ) {
        adminSemesterEventService.editEvents(semesterId, request);
    }

    // 선택한 기수의 행사 삭제
    @Override
    @DeleteMapping("/{semesterEventId}")
    public void deleteEvent(
            @PathVariable Long semesterId,
            @PathVariable Long semesterEventId
    ) {
        adminSemesterEventService.deleteEvent(semesterId, semesterEventId);
    }
}
