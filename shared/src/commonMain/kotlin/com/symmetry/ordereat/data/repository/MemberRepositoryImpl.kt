package com.symmetry.ordereat.data.repository

import com.symmetry.ordereat.data.local.AppPreferences
import com.symmetry.ordereat.data.local.MemberDao
import com.symmetry.ordereat.data.local.MemberEntity
import com.symmetry.ordereat.data.mapper.toDomain
import com.symmetry.ordereat.data.mapper.toDto
import com.symmetry.ordereat.data.remote.ApiException
import com.symmetry.ordereat.data.remote.OrderEatApi
import com.symmetry.ordereat.data.remote.SyncMembersPayload
import com.symmetry.ordereat.data.sync.UploadScheduler
import com.symmetry.ordereat.data.time.TAIPEI
import com.symmetry.ordereat.domain.model.Member
import com.symmetry.ordereat.domain.repository.AppClock
import com.symmetry.ordereat.domain.repository.MemberRepository
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.format
import kotlinx.datetime.format.char
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant
import kotlin.uuid.Uuid

class MemberRepositoryImpl(
    private val dao: MemberDao,
    private val api: OrderEatApi,
    private val prefs: AppPreferences,
    private val clock: AppClock,
    private val scheduler: UploadScheduler,
) : MemberRepository {

    override fun observeMembers(): Flow<List<Member>> = dao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun addMember(name: String): Member {
        val entity = MemberEntity(
            id = newMemberId(),
            name = name.trim(),
            active = true,
            updatedAt = clock.nowMillis(),
            sortOrder = dao.maxSortOrder() + 1,
        )
        dao.upsert(entity)
        markDirty()
        return entity.toDomain()
    }

    override suspend fun updateMember(member: Member) {
        val existing = dao.getAll().firstOrNull { it.id == member.id } ?: return
        dao.upsert(existing.copy(name = member.name.trim(), active = member.active, updatedAt = clock.nowMillis()))
        markDirty()
    }

    /** 把整份名單備份到 Sheet；回傳是否成功（沒有異動也算成功） */
    suspend fun uploadIfDirty(): Boolean {
        if (!prefs.isMembersDirty()) return true
        val members = dao.getAll()
        try {
            if (members.isNotEmpty()) {
                api.syncMembers(SyncMembersPayload(members.map { it.toDto(formatTime(it.updatedAt)) }))
            }
        } catch (e: ApiException) {
            return false
        }
        // 上傳成功才清旗標，中途被取消就會留著下次再傳。清完再比對一次，上傳途中的異動才不會漏
        withContext(NonCancellable) {
            prefs.setMembersDirty(false)
            if (dao.getAll() != members) prefs.setMembersDirty(true)
        }
        return true
    }

    suspend fun markDirty() {
        prefs.setMembersDirty(true)
        scheduler.schedule()
    }

    companion object {
        private val TIME_FORMAT = LocalDateTime.Format {
            date(LocalDate.Formats.ISO)
            char(' ')
            hour()
            char(':')
            minute()
            char(':')
            second()
        }

        internal fun formatTime(millis: Long): String =
            Instant.fromEpochMilliseconds(millis).toLocalDateTime(TAIPEI).format(TIME_FORMAT)

        fun newMemberId(): String = "u_" + Uuid.random().toString().replace("-", "").take(8)
    }
}
