package com.neki.domain.user.models

import com.neki.core.domain.BaseTimeEntity
import jakarta.persistence.*
import org.hibernate.annotations.DynamicUpdate

/**
 * fileName       : User
 * author         : darren
 * date           : 2025. 12. 18. 18:45
 * description    : User Entity
 */
@DynamicUpdate
@Entity
@Table(name = "TB_USERS")
class User(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null,

    @Column(nullable = false)
    var email: String?,

    @Column(nullable = true)
    var password: String,

    @Column(nullable = true, length = 512)
    var oid: String?,

    @Column(nullable = false, length = 10)
    var name: String?,

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    val providerType: ProviderType,

    @Convert(converter = ProfileImageIdConverter::class)
    @Column(name = "profile_image_id", nullable = true, length = 255)
    var profileImageId: Long?,

    @Column(name = "role", nullable = false, length = 255)
    var roles: String = RoleType.USER.role,
) : BaseTimeEntity() {
    constructor(
        email: String?,
        name: String?,
        oid: String?,
        roles: String,
        providerType: ProviderType,
        profileImageId: Long?,
    ) : this(
        email = email ?: "NO_EMAIL",
        password = "NO_PASS",
        oid = oid,
        name = name,
        providerType = providerType,
        roles = roles,
        profileImageId = profileImageId,
    )

    fun updateName(newName: String) {
        this.name = newName
    }

    fun updateProfileImage(newProfileImageId: Long?) {
        this.profileImageId = newProfileImageId
    }

    fun withdraw() {
        this.email = null
        this.oid = null
    }

    /** 탈퇴하면 oid 를 지운다 (withdraw). countActiveUsers 와 같은 기준 */
    fun isWithdrawn(): Boolean = oid == null

    fun hasRole(role: RoleType): Boolean = roles.split(',').any { it.trim() == role.role }
}

/** V1의 VARCHAR 컬럼에 미디어 ID를 숫자 문자열로 저장한다. */
@Converter
class ProfileImageIdConverter : AttributeConverter<Long, String> {
    override fun convertToDatabaseColumn(attribute: Long?): String? = attribute?.toString()

    override fun convertToEntityAttribute(dbData: String?): Long? = dbData?.toLongOrNull()
}

enum class RoleType(val role: String, val roleName: String) {
    USER("ROLE_USER", "일반"),
    ADMIN("ROLE_ADMIN", "관리자"),
}
