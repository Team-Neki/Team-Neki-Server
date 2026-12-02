package com.neki.domain.pose.infra.persist

import com.neki.core.domain.vo.SortOrder
import com.neki.domain.pose.dto.PoseQuery
import com.neki.domain.pose.infra.persist.jpa.JpaPoseRepository
import com.neki.domain.pose.infra.persist.jpa.PosesQueryRepository
import com.neki.domain.pose.models.HeadCount
import com.neki.domain.pose.models.Pose
import com.neki.domain.pose.models.PoseRelation
import com.neki.domain.pose.models.PoseSort
import com.neki.domain.pose.models.PoseWithScrap
import com.neki.domain.pose.repository.PoseRepository
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Repository

/**
 * fileName       : PoseRepositoryAdapter
 * author         : darren
 * date           : 2026. 1. 27. 17:11
 * description    :
 */
@Repository
class PoseRepositoryAdapter(
    private val jpaRepository: JpaPoseRepository,
    private val queryRepository: PosesQueryRepository,
) : PoseRepository {

    override fun getOwnedPoseWithScrap(userId: Long, poseId: Long): PoseWithScrap? =
        queryRepository.findOwnedPoseWithScrap(userId, poseId)

    override fun saveAll(poses: List<Pose>): List<Pose> = jpaRepository.saveAll(poses)

    override fun findById(poseId: Long): Pose? = jpaRepository.findByIdOrNull(poseId)

    override fun existsByMediaIdIn(mediaIds: List<Long>): Boolean = jpaRepository.existsByMediaIdIn(mediaIds)

    override fun listPosesWithScrap(
        userId: Long,
        offset: Int,
        limit: Int,
        headCount: HeadCount?,
        relation: PoseRelation?,
        sort: PoseSort,
    ): List<PoseWithScrap> = queryRepository.listPosesWithScrap(userId, offset, limit, headCount, relation, sort)

    override fun countFilteredPoses(headCount: HeadCount?, relation: PoseRelation?): Long =
        queryRepository.countFilteredPoses(headCount, relation)

    override fun countOwnedScrapPoses(userId: Long): Long = queryRepository.countOwnedScrapPoses(userId)

    override fun findExistingSourceKeys(sourceKeys: Collection<String>): Set<String> =
        queryRepository.findExistingSourceKeys(sourceKeys)

    override fun listOwnedScrapPoses(userId: Long, offset: Int, limit: Int, sortOrder: SortOrder): List<Pose> =
        queryRepository.findOwnedScrapPoses(userId, offset, limit, sortOrder)

    override fun findAll(query: PoseQuery.GetAllPoses): List<Pose> = queryRepository.findAll(query)

    override fun count(query: PoseQuery.GetAllPoses): Long =
        queryRepository.countFilteredPoses(query.headCount, query.relation)

    override fun existsPose(poseId: Long): Boolean = jpaRepository.existsById(poseId)

    override fun countPoses(headCount: HeadCount, excludeIds: List<Long>): Long =
        queryRepository.countPoses(headCount, excludeIds)

    override fun findPoseByOffset(offset: Long, headCount: HeadCount, excludeIds: List<Long>): Pose? =
        queryRepository.findPoseByOffset(offset, headCount, excludeIds)
}
