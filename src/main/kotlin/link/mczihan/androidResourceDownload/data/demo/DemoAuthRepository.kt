package link.mczihan.androidResourceDownload.data.demo

import link.mczihan.androidResourceDownload.data.auth.AuthRepository
import link.mczihan.androidResourceDownload.data.auth.EmailCodeChallenge
import link.mczihan.androidResourceDownload.domain.model.AuthSession
import link.mczihan.androidResourceDownload.domain.model.User

/**
 * 演示模式用的登录仓库：不访问后端，任意登录方式都直接返回假账号。
 * 账号角色与安卓端一致：GitHub 登录拿到管理员，QQ / 邮箱登录拿到普通用户。
 */
class DemoAuthRepository : AuthRepository {
    private var session: AuthSession? = null

    override suspend fun restoreSession(): AuthSession? = session

    override suspend fun currentSession(): AuthSession? = session

    override suspend fun requestEmailCode(email: String): EmailCodeChallenge = EmailCodeChallenge(60)

    override suspend fun loginWithEmail(
        email: String,
        code: String,
        deviceId: String,
    ): AuthSession = authenticate(DemoContent.emailUser(email))

    override suspend fun completeGitHubLogin(
        code: String,
        codeVerifier: String,
        deviceId: String,
    ): AuthSession = authenticate(DemoContent.githubUser())

    override suspend fun loginWithQq(
        accessToken: String,
        openId: String,
        deviceId: String,
    ): AuthSession = authenticate(DemoContent.qqUser())

    override suspend fun refreshSession(): AuthSession? = session

    override suspend fun synchronizeUser(): AuthSession? = session

    override suspend fun logout(session: AuthSession?) {
        this.session = null
    }

    private fun authenticate(user: User): AuthSession = AuthSession(
        accessToken = "demo-access-token",
        refreshToken = "demo-refresh-token",
        expiresAtEpochMillis = Long.MAX_VALUE,
        user = user,
    ).also { session = it }
}
