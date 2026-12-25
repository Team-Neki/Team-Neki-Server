package com.neki.admin.dictionary.api.controller

import com.neki.admin.dictionary.api.dto.DictionaryAdminConverter
import com.neki.admin.dictionary.api.dto.DictionaryAdminDto
import com.neki.admin.dictionary.application.AdminDictionaryFacade
import com.neki.core.api.dto.BaseResponse
import com.neki.domain.dictionary.dto.DictionaryCommand
import io.swagger.v3.oas.annotations.Operation
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

/**
 * 검색 사전 (카테고리 -> 키워드 -> 동의어·오타·축약어). 글자는 앞뒤 공백만 지우고 입력 그대로 저장한다.
 * 저장한 내용은 버전을 만들어 발행해야 S3 에 반영된다 (PublicationAdminController).
 */
@RestController
@RequestMapping("/admin/dictionary")
class DictionaryAdminController(private val facade: AdminDictionaryFacade) {

    @Operation(summary = "카테고리 목록", description = "id 오름차순. keywordCount 는 카테고리의 키워드 수다.")
    @GetMapping("/categories")
    fun getCategories(): BaseResponse<List<DictionaryAdminDto.Response.CategoryInfo>> =
        BaseResponse(data = facade.getCategories().map { DictionaryAdminConverter.toResponse(it) })

    @Operation(summary = "카테고리 추가", description = "이름은 앞뒤 공백을 지운 뒤 1~50자. 이미 있는 이름이면 409 D-22 이다.")
    @ResponseStatus(HttpStatus.CREATED)
    @PostMapping("/categories")
    fun addCategory(
        @RequestBody request: DictionaryAdminDto.Request.SaveCategory,
    ): BaseResponse<DictionaryAdminDto.Response.CategoryInfo> = BaseResponse(
        data = DictionaryAdminConverter.toResponse(
            facade.addCategory(DictionaryAdminConverter.toAddCommand(request)),
        ),
    )

    @Operation(summary = "카테고리 이름 변경", description = "이미 있는 이름이면 409 D-22, 없는 카테고리면 400 D-04 다.")
    @PatchMapping("/categories/{categoryId}")
    fun renameCategory(
        @PathVariable categoryId: Long,
        @RequestBody request: DictionaryAdminDto.Request.SaveCategory,
    ): BaseResponse<DictionaryAdminDto.Response.CategoryInfo> = BaseResponse(
        data = DictionaryAdminConverter.toResponse(
            facade.renameCategory(DictionaryAdminConverter.toRenameCommand(categoryId, request)),
        ),
    )

    @Operation(summary = "카테고리 삭제", description = "키워드가 있으면 400 D-23 이다.")
    @DeleteMapping("/categories/{categoryId}")
    fun deleteCategory(@PathVariable categoryId: Long): BaseResponse<Any> {
        facade.deleteCategory(DictionaryCommand.DeleteCategory(categoryId))
        return BaseResponse(data = null)
    }

    @Operation(
        summary = "키워드 목록",
        description = "키워드 오름차순. query 를 넘기면 키워드나 변형어 중 하나라도 대소문자 무시 부분일치하는 키워드만 남긴다.",
    )
    @GetMapping("/categories/{categoryId}/keywords")
    fun getKeywords(
        @PathVariable categoryId: Long,
        @Valid request: DictionaryAdminDto.Request.GetKeywords,
    ): BaseResponse<DictionaryAdminDto.Response.GetKeywords> = BaseResponse(
        data = DictionaryAdminConverter.toResponse(
            facade.getKeywords(DictionaryAdminConverter.toQuery(categoryId, request)),
        ),
    )

    @Operation(
        summary = "키워드 추가",
        description = """
            요청 안에서 같은 글자가 두 번 나오면 400 D-01, 같은 카테고리의 다른 키워드·변형어와 글자가 겹치면 409 D-21 다.
            대소문자가 다르면 다른 글자로 본다. 다른 카테고리와는 겹쳐도 된다.
        """,
    )
    @ResponseStatus(HttpStatus.CREATED)
    @PostMapping("/categories/{categoryId}/keywords")
    fun addKeyword(
        @PathVariable categoryId: Long,
        @RequestBody request: DictionaryAdminDto.Request.SaveKeyword,
    ): BaseResponse<DictionaryAdminDto.Response.KeywordInfo> = BaseResponse(
        data = DictionaryAdminConverter.toResponse(
            facade.addKeyword(DictionaryAdminConverter.toAddCommand(categoryId, request)),
        ),
    )

    @Operation(
        summary = "키워드 수정",
        description = "키워드 글자와 세 목록을 통째로 바꾼다. 자기 키워드의 기존 글자는 그대로 두거나 자리를 바꿔도 된다.",
    )
    @PutMapping("/keywords/{keywordId}")
    fun updateKeyword(
        @PathVariable keywordId: Long,
        @RequestBody request: DictionaryAdminDto.Request.SaveKeyword,
    ): BaseResponse<DictionaryAdminDto.Response.KeywordInfo> = BaseResponse(
        data = DictionaryAdminConverter.toResponse(
            facade.updateKeyword(DictionaryAdminConverter.toUpdateCommand(keywordId, request)),
        ),
    )

    @Operation(
        summary = "키워드 일괄 등록",
        description = """
            CSV 업로드용. 카테고리는 이름으로 찾고, 같은 카테고리에 같은 키워드가 있으면 세 목록을 통째로 바꾼다.
            한 행이라도 틀리면(없는 카테고리, 글자 규칙 위반, 다른 키워드·다른 행과 글자 겹침) 아무것도 저장하지 않고
            200 에 errors 로 행별 사유를 준다. rows 가 비었거나 1000행을 넘으면 400 D-01 이다.
        """,
    )
    @PostMapping("/keywords/bulk")
    fun bulkUpsertKeywords(
        @RequestBody request: DictionaryAdminDto.Request.BulkKeywords,
    ): BaseResponse<DictionaryAdminDto.Response.BulkKeywords> = BaseResponse(
        data = DictionaryAdminConverter.toResponse(
            facade.bulkUpsertKeywords(DictionaryAdminConverter.toBulkCommand(request)),
        ),
    )

    @Operation(summary = "키워드 삭제", description = "변형어도 함께 지운다.")
    @DeleteMapping("/keywords/{keywordId}")
    fun deleteKeyword(@PathVariable keywordId: Long): BaseResponse<Any> {
        facade.deleteKeyword(DictionaryCommand.DeleteKeyword(keywordId))
        return BaseResponse(data = null)
    }
}
