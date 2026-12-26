package com.neki.admin.collaboration.api.dto

import com.neki.core.domain.vo.Pagination
import com.neki.domain.collaboration.dto.CollaborationCommand
import com.neki.domain.collaboration.dto.CollaborationListing
import com.neki.domain.collaboration.dto.CollaborationQuery
import com.neki.domain.collaboration.models.Collaboration
import com.neki.domain.collaboration.models.CollaborationSourceType
import com.neki.domain.collaboration.models.CollaborationStatus
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Size
import java.time.LocalDate
import java.time.LocalDateTime

object CollaborationAdminDto {

    class Request {
        data class GetCollaborations(
            val brandId: Long? = null,
            val hidden: Boolean? = null,
            val status: CollaborationStatus? = null,
            val keyword: String? = null,
            @field:Min(value = 0, message = "page는 0 이상이어야 합니다.")
            val page: Int = DEFAULT_PAGE,
            @field:Min(value = 1, message = "size는 1 이상이어야 합니다.")
            @field:Max(value = MAX_SIZE, message = "size는 {value} 이하여야 합니다.")
            val size: Int = DEFAULT_SIZE,
        ) {
            fun toQuery(): CollaborationQuery.GetAllCollaborations = CollaborationQuery.GetAllCollaborations(
                brandId = brandId,
                hidden = hidden,
                status = status,
                keyword = keyword?.trim()?.ifEmpty { null },
                pagination = Pagination(page, size),
            )
        }

        /** 관리자 값 전체를 바꾼다. 빠뜨린 필드는 null 과 같아 수집한 값으로 돌아간다 */
        data class OverrideCollaboration(
            @field:NotNull(message = "hidden은 필수 입력값입니다.")
            val hidden: Boolean?,
            @field:Size(max = 255, message = "title은 {max}자 이하여야 합니다.")
            val title: String? = null,
            @field:Size(max = 10_000, message = "excerpt는 {max}자 이하여야 합니다.")
            val excerpt: String? = null,
            val period: Period? = null,
        ) {
            data class Period(val startDate: LocalDate? = null, val endDate: LocalDate? = null)

            fun toCommand(collaborationId: Long): CollaborationCommand.OverrideCollaboration =
                CollaborationCommand.OverrideCollaboration(
                    collaborationId = collaborationId,
                    hidden = hidden!!,
                    title = title?.trim()?.ifEmpty { null },
                    excerpt = excerpt?.trim()?.ifEmpty { null },
                    period = period?.let { Collaboration.AdminPeriod(it.startDate, it.endDate) },
                )
        }

        companion object {
            const val DEFAULT_PAGE = 0
            const val DEFAULT_SIZE = 20
            const val MAX_SIZE = 100L
        }
    }

    class Response {
        /** brands 는 brandId 를 뺀 나머지 조건에 맞는 콜라보가 있는 브랜드다. 브랜드 필터의 선택지로 쓴다 */
        data class GetCollaborations(
            val totalCount: Long,
            val totalPages: Int,
            val brands: List<BrandCount>,
            val collaborations: List<Item>,
        ) {
            /** 삭제된 브랜드면 brandName 은 null 이다 */
            data class BrandCount(val brandId: Long, val brandName: String?, val count: Int)

            /**
             * title·startDate·endDate·status 는 앱에 보이는 값이다. 삭제된 브랜드면 brandName 은 null 이다.
             * edited 는 제목·본문·기간 중 관리자가 고친 값이 있는지다. 숨김은 hidden 으로 따로 본다.
             */
            data class Item(
                val id: Long,
                val brandId: Long,
                val brandName: String?,
                val sourceType: CollaborationSourceType,
                val sourceUrl: String,
                val title: String?,
                val startDate: LocalDate?,
                val endDate: LocalDate?,
                val status: CollaborationStatus,
                val publishedOn: LocalDate?,
                val firstObservedAt: LocalDateTime,
                val hidden: Boolean,
                val edited: Boolean,
                // 화면은 apps/api 의 /file/image/{storageKey} 로 조립한다
                val mainImageStorageKey: String?,
            )

            companion object {
                fun of(
                    listing: CollaborationListing,
                    brandNames: Map<Long, String>,
                    mainImageKeys: Map<Long, String>,
                    today: LocalDate,
                ): GetCollaborations = GetCollaborations(
                    totalCount = listing.page.totalCount,
                    totalPages = listing.page.totalPages,
                    brands = listing.countByBrandId
                        .map { (brandId, count) -> BrandCount(brandId, brandNames[brandId], count) }
                        .sortedWith(compareBy(nullsLast()) { it.brandName }),
                    collaborations = listing.page.items.map {
                        Item(
                            id = it.id,
                            brandId = it.brandId,
                            brandName = brandNames[it.brandId],
                            sourceType = it.sourceType,
                            sourceUrl = it.sourceUrl,
                            title = it.displayTitle,
                            startDate = it.startDate,
                            endDate = it.endDate,
                            status = it.statusOn(today),
                            publishedOn = it.publishedOn,
                            firstObservedAt = it.firstObservedAt,
                            hidden = it.adminHidden,
                            edited = it.adminTitle != null || it.adminExcerpt != null || it.adminPeriodOverride,
                            mainImageStorageKey = mainImageKeys[it.id],
                        )
                    },
                )
            }
        }

        /** status 는 앱에 보이는 상태다. admin 의 값이 null 이면 collected 의 값이 앱에 나간다 */
        data class GetCollaboration(
            val id: Long,
            val brandId: Long,
            val brandName: String?,
            val sourceType: CollaborationSourceType,
            val sourceUrl: String,
            val status: CollaborationStatus,
            val publishedOn: LocalDate?,
            val firstObservedAt: LocalDateTime,
            val collected: Collected,
            val admin: Admin,
            // 원문 순서. 첫 번째가 대표 이미지다
            val imageStorageKeys: List<String>,
        ) {
            data class Collected(
                val title: String?,
                val excerpt: String?,
                val startDate: LocalDate?,
                val endDate: LocalDate?,
            )

            /** 저장 요청과 같은 모양이라 그대로 고쳐서 PUT 으로 보낼 수 있다 */
            data class Admin(val hidden: Boolean, val title: String?, val excerpt: String?, val period: Period?)

            data class Period(val startDate: LocalDate?, val endDate: LocalDate?)

            companion object {
                fun of(
                    collaboration: Collaboration,
                    brandName: String?,
                    imageStorageKeys: List<String>,
                    today: LocalDate,
                ): GetCollaboration = GetCollaboration(
                    id = collaboration.id,
                    brandId = collaboration.brandId,
                    brandName = brandName,
                    sourceType = collaboration.sourceType,
                    sourceUrl = collaboration.sourceUrl,
                    status = collaboration.statusOn(today),
                    publishedOn = collaboration.publishedOn,
                    firstObservedAt = collaboration.firstObservedAt,
                    collected = Collected(
                        collaboration.title,
                        collaboration.excerpt,
                        collaboration.startOn,
                        collaboration.endOn,
                    ),
                    admin = Admin(
                        hidden = collaboration.adminHidden,
                        title = collaboration.adminTitle,
                        excerpt = collaboration.adminExcerpt,
                        period = if (collaboration.adminPeriodOverride) {
                            Period(collaboration.adminStartOn, collaboration.adminEndOn)
                        } else {
                            null
                        },
                    ),
                    imageStorageKeys = imageStorageKeys,
                )
            }
        }
    }
}
