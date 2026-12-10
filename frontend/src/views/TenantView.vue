<template>
  <div class="tenant-page">
    <AppHeader :username="user?.nickname || user?.username" :role="user?.role"
               :avatar="user?.avatarBase64 || user?.avatar || '/uploads/avatars/default.png'" @logout="handleLogout"
               @profile="showProfile = true">
      <template #nav>
        <a href="#" :class="{ active: activeTab === 'search' }" @click.prevent="activeTab = 'search'">找房源</a>
        <a href="#" :class="{ active: activeTab === 'appointments' }" @click.prevent="activeTab = 'appointments'">预约记录</a>
        <a href="#" :class="{ active: activeTab === 'messages' }" @click.prevent="showChat = true">
          我的消息
          <span class="badge" v-if="chatUnread">{{ chatUnread }}</span>
        </a>
        <a href="#" :class="{ active: activeTab === 'notifications' }" @click.prevent="activeTab = 'notifications'">
          通知中心
          <span class="badge" v-if="notifUnread">{{ notifUnread }}</span>
        </a>
        <a href="#" :class="{ active: activeTab === 'favorites' }" @click.prevent="activeTab = 'favorites'">我的收藏</a>
        <a href="#" :class="{ active: activeTab === 'landlord' }" @click.prevent="activeTab = 'landlord'">成为房东</a>
      </template>
    </AppHeader>

    <div class="container">
      <!-- Search Section -->
      <div v-if="activeTab === 'search'" class="tab-content">
        <section class="tenant-hero" v-reveal>
          <div class="tenant-hero-copy">
            <p class="kicker">RENT SMARTER</p>
            <h1>找到你的理想家</h1>
            <p>真实房源实时更新，预约、审批、通知全程透明可溯</p>
          </div>
          <div class="tenant-hero-stats">
            <div><strong>{{ houseStore.houses.length }}</strong><span>在找房源</span></div>
            <div><strong>{{ favStore.favorites.length }}</strong><span>我的收藏</span></div>
            <div><strong>{{ aptStore.appointments.length }}</strong><span>预约记录</span></div>
          </div>
        </section>
        <HouseFilter @search="handleSearch" @reset="handleReset" />

        <div v-if="houseStore.loading" class="loading-grid">
          <div class="skeleton-card" v-for="i in 6" :key="i">
            <div class="skeleton-img"></div>
            <div class="skeleton-body">
              <div class="skeleton-line w-70"></div>
              <div class="skeleton-line w-40"></div>
              <div class="skeleton-line w-60"></div>
            </div>
          </div>
        </div>

        <div v-else-if="houseStore.houses.length === 0" class="empty-state">
          <span class="empty-icon">🔍</span>
          <p>暂无符合条件的房源</p>
          <button class="btn btn-outline" @click="handleReset">清除筛选</button>
        </div>

        <div v-else class="house-grid">
          <HouseCard v-for="(h, i) in houseStore.houses" :key="h.id" :house="h" @open="viewDetail(h.id)"
                     v-reveal="{ delay: (i % 3) * 70 }">
            <template #actions="{ house }">
              <button class="btn btn-sm" @click="viewDetail(house.id)">查看详情</button>
              <button class="btn btn-sm btn-accent" @click="bookHouse(house.id)">预约看房</button>
              <button
                class="btn-icon"
                :class="{ favorited: favStore.isFavorited(house.id) }"
                @click="toggleFav(house.id)"
                :title="favStore.isFavorited(house.id) ? '取消收藏' : '收藏'"
              >
                <svg width="16" height="16" viewBox="0 0 24 24" :fill="favStore.isFavorited(house.id) ? 'currentColor' : 'none'" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M20.84 4.61a5.5 5.5 0 0 0-7.78 0L12 5.67l-1.06-1.06a5.5 5.5 0 0 0-7.78 7.78l1.06 1.06L12 21.23l7.78-7.78 1.06-1.06a5.5 5.5 0 0 0 0-7.78z"/></svg>
              </button>
            </template>
          </HouseCard>
        </div>
        <AppPagination v-if="houseStore.total > pageSize" :current="page" :total="houseStore.total" :pageSize="pageSize" @change="onPageChange" />
      </div>

      <!-- Appointments Section -->
      <div v-if="activeTab === 'appointments'" class="tab-content">
        <AppointmentTable
          :appointments="aptStore.appointments"
          :isLandlord="false"
          @cancel="handleCancelAppointment"
          @delete="handleDeleteAppointment"
          @flow="openFlow"
        />
      </div>

      <!-- Favorites Section -->
      <div v-if="activeTab === 'favorites'" class="tab-content">
        <div v-if="favStore.favorites.length === 0" class="empty-state">
          <span class="empty-icon">💗</span>
          <p>还没有收藏房源</p>
          <button class="btn btn-outline" @click="activeTab = 'search'">去发现好房</button>
        </div>
        <div v-else class="house-grid">
          <HouseCard v-for="(f, i) in favStore.favorites" :key="f.id" :house="f.house || f"
                     @open="viewDetail((f.house || f).id)"
                     v-reveal="{ delay: (i % 3) * 70 }">
            <template #actions="{ house }">
              <button class="btn btn-sm" @click="viewDetail(house.id)">查看详情</button>
              <button class="btn btn-sm btn-accent" @click="bookHouse(house.id)">预约看房</button>
              <button class="btn btn-sm btn-danger" @click="removeFav(house.id)">取消收藏</button>
            </template>
          </HouseCard>
        </div>
      </div>

      <!-- Notification Center -->
      <div v-if="activeTab === 'notifications'" class="tab-content">
        <NotificationCenter
            ref="notificationCenterRef"
            @open-related="handleNotificationClick"
            @unread-change="notifUnread = $event"
        />
      </div>

      <!-- Become Landlord -->
      <div v-if="activeTab === 'landlord'" class="tab-content">
        <div class="landlord-apply-card" v-reveal>
          <h3>成为房东</h3>
          <p class="apply-sub">提交入驻申请，管理员审核通过后即可发布房源。全流程：申请 → 审核 → 升级房东 → 实名认证 →
            发布房源</p>

          <div class="apply-status">
            <template v-if="application.status === 'approved'">
              <div class="status-banner success">✅
                入驻申请已通过！请退出后重新登录以激活房东身份，然后完成实名认证即可发布房源。
              </div>
            </template>
            <template v-else-if="application.status === 'pending'">
              <div class="status-banner warn">⏳ 入驻申请审核中，管理员会尽快处理，审核结果将通过通知中心告知。</div>
            </template>
            <template v-else-if="application.status === 'rejected'">
              <div class="status-banner danger">❌ 上次申请未通过：{{
                  application.reviewNote || '资料不完整'
                }}。修改资料后可重新提交。
              </div>
              <div class="form-group">
                <label>真实姓名 <span class="required">*</span></label>
                <input v-model="applyForm.realName" placeholder="请输入真实姓名"/>
              </div>
              <div class="form-group">
                <label>联系电话 <span class="required">*</span></label>
                <input v-model="applyForm.phone" maxlength="20" placeholder="请输入联系电话"/>
              </div>
              <button class="btn btn-block" @click="submitApplication">重新提交申请</button>
            </template>
            <template v-else>
              <p class="apply-empty">您还没有提交入驻申请</p>
              <div class="form-group">
                <label>真实姓名 <span class="required">*</span></label>
                <input v-model="applyForm.realName" placeholder="请输入真实姓名"/>
              </div>
              <div class="form-group">
                <label>联系电话 <span class="required">*</span></label>
                <input v-model="applyForm.phone" maxlength="20" placeholder="请输入联系电话"/>
              </div>
              <button class="btn btn-block" @click="submitApplication">提交入驻申请</button>
            </template>
          </div>

          <div class="verify-card">
            <div class="verify-title">
              <span>实名认证（人工审核）</span>
              <small v-if="Number(user?.realNameVerified) === 1" class="verified">已实名</small>
              <small v-else class="unverified">未实名</small>
            </div>
            <p class="apply-sub" v-if="Number(user?.realNameVerified) !== 1">
              提交真实姓名与身份证号，管理员人工核验通过后生效。</p>
            <template v-if="Number(user?.realNameVerified) !== 1">
              <template v-if="identity.status === 'pending'">
                <div class="status-banner warn">⏳ 实名认证审核中，请耐心等待。</div>
              </template>
              <template v-else>
                <div class="status-banner danger" v-if="identity.status === 'rejected'">
                  ❌ 上次实名认证未通过：{{ identity.reviewNote || '信息核验未通过' }}，可修改后重新提交。
                </div>
                <div class="form-group">
                  <label>真实姓名 <span class="required">*</span></label>
                  <input v-model="identityForm.realName" placeholder="请输入真实姓名"/>
                </div>
                <div class="form-group">
                  <label>身份证号 <span class="required">*</span></label>
                  <input v-model="identityForm.idCardNo" maxlength="18" placeholder="请输入18位身份证号"/>
                </div>
                <button class="btn btn-block" @click="submitIdentity">
                  {{ identity.status === 'rejected' ? '重新提交实名认证' : '提交实名认证' }}
                </button>
              </template>
            </template>
          </div>
        </div>
      </div>
    </div>

    <!-- Profile Modal -->
    <AppModal :visible="showProfile" title="个人信息" @close="showProfile = false">
      <div class="avatar-block">
        <img :src="user?.avatarBase64 || user?.avatar || '/uploads/avatars/default.png'" alt="头像"/>
        <label class="btn btn-sm">
          更换头像
          <input type="file" accept="image/*" hidden @change="handleAvatarChange"/>
        </label>
      </div>
      <div class="form-group">
        <label>昵称</label>
        <input v-model="profileForm.nickname" placeholder="设置你的昵称"/>
      </div>
      <button class="btn btn-block" @click="handleSaveNickname">保存昵称</button>
      <div class="form-group">
        <label>用户名</label>
        <input :value="user?.username" disabled />
      </div>
      <div class="form-group">
        <label>角色</label>
        <input :value="roleLabelComputed" disabled/>
      </div>
      <div class="verify-card">
        <div class="verify-title"><span>修改密码</span></div>
        <div class="form-group">
          <label>旧密码 <span class="required">*</span></label>
          <input v-model="passwordForm.oldPassword" type="password" placeholder="请输入当前密码"
                 autocomplete="current-password"/>
        </div>
        <div class="form-group">
          <label>新密码 <span class="required">*</span></label>
          <input v-model="passwordForm.newPassword" type="password" placeholder="不少于6位"
                 autocomplete="new-password"/>
        </div>
        <div class="form-group">
          <label>确认新密码 <span class="required">*</span></label>
          <input v-model="passwordForm.confirmNewPassword" type="password" placeholder="再次输入新密码"
                 autocomplete="new-password"/>
        </div>
        <button class="btn btn-block" @click="handleChangePassword">保存修改</button>
      </div>
    </AppModal>

    <AppAlert :visible="!!alertMsg" :message="alertMsg" :type="alertType" @close="alertMsg = ''" />
    <AppConfirm
        :visible="confirmState.visible"
        :title="confirmState.title"
        :message="confirmState.message"
        @confirm="confirmAction"
        @cancel="confirmState.visible = false"
    />
    <AppointmentFlow
        :visible="showFlow"
        :appointment="flowAppointment"
        :flows="flowRecords"
        @close="showFlow = false"
    />

    <ChatPanel
        :current-user-id="Number(user?.id) || 0"
        :current-user-name="user?.nickname || user?.username || '我'"
        :visible="showChat"
        @close="showChat = false"
        @unread="chatUnread = $event"
        @incoming="handleIncomingChat"
        @error="msg => showAlert(msg, 'error')"
    />
  </div>
</template>

<script setup>
import {computed, onMounted, reactive, ref, watch} from 'vue'
import {useRouter} from 'vue-router'
import {useHouseStore} from '../stores/houses'
import {useAppointmentStore} from '../stores/appointments'
import {useFavoriteStore} from '../stores/favorites'
import {useAuthStore} from '../stores/auth'
import {changePassword, updateNickname, uploadAvatar} from '../api/users'
import {submitLandlordApplication, getMyLandlordApplication, getLandlordProfile} from '../api/landlordApplications'
import {getMyIdentityVerification, submitIdentityVerification} from '../api/identity'
import {getNotificationUnreadCount} from '../api/notifications'
import {useWebSocket} from '../composables/useWebSocket'
import {roleLabel} from '../composables/useAuth'
import {useAlert} from '../composables/useAlert'
import AppHeader from '../components/AppHeader.vue'
import HouseFilter from '../components/HouseFilter.vue'
import HouseCard from '../components/HouseCard.vue'
import AppointmentTable from '../components/AppointmentTable.vue'
import AppointmentFlow from '../components/AppointmentFlow.vue'
import NotificationCenter from '../components/NotificationCenter.vue'
import AppPagination from '../components/AppPagination.vue'
import AppModal from '../components/AppModal.vue'
import AppAlert from '../components/AppAlert.vue'
import AppConfirm from '../components/AppConfirm.vue'
import ChatPanel from '../components/ChatPanel.vue'

const router = useRouter()
const houseStore = useHouseStore()
const aptStore = useAppointmentStore()
const favStore = useFavoriteStore()
const authStore = useAuthStore()

const user = computed(() => authStore.user || {})

const activeTab = ref('search')
const page = ref(1)
const pageSize = ref(10)
const searchParams = ref({})
const showProfile = ref(false)
const {alertMsg, alertType, showAlert} = useAlert()
const passwordForm = reactive({oldPassword: '', newPassword: '', confirmNewPassword: ''})
const profileForm = reactive({nickname: user.value?.nickname || user.value?.username || ''})
const confirmState = reactive({visible: false, title: '', message: '', handler: null})
const showFlow = ref(false)
const flowAppointment = ref(null)
const flowRecords = ref([])
const showChat = ref(false)
const chatUnread = ref(0)
const notifUnread = ref(0)
const notificationCenterRef = ref(null)
const application = ref({})
const identity = ref({})
const applyForm = reactive({realName: '', phone: ''})
const identityForm = reactive({realName: '', idCardNo: ''})

const roleLabelComputed = computed(() => roleLabel(user.value.role))
const {notification, connect, disconnect} = useWebSocket()

function askConfirm(title, message, handler) {
  confirmState.title = title
  confirmState.message = message
  confirmState.handler = handler
  confirmState.visible = true
}

function confirmAction() {
  const handler = confirmState.handler
  confirmState.visible = false
  if (handler) handler()
}

async function loadHouses() {
  await houseStore.fetchHouses({...searchParams.value, status: 'NORMAL', page: page.value, pageSize: pageSize.value})
  await favStore.fetchFavorites()
}

async function loadApplication() {
  try {
    const res = await getMyLandlordApplication()
    application.value = res.data?.data?.application || {}
    applyForm.realName = application.value.realName || ''
    applyForm.phone = application.value.phone || ''
  } catch {
    application.value = {}
  }
  try {
    const res = await getMyIdentityVerification()
    identity.value = res.data?.data?.verification || {}
    identityForm.realName = identity.value.realName || ''
  } catch {
    identity.value = {}
  }
  try {
    const profileRes = await getLandlordProfile()
    if (profileRes.data?.data?.user) {
      authStore.updateUser(profileRes.data.data.user)
    }
  } catch {
    /* 静默 */
  }
}

async function loadNotifUnread() {
  try {
    const res = await getNotificationUnreadCount()
    notifUnread.value = Number(res.data?.data?.unread) || 0
  } catch {
    /* 静默 */
  }
}

async function submitApplication() {
  if (!applyForm.realName.trim()) {
    showAlert('请填写真实姓名', 'error');
    return
  }
  if (!applyForm.phone.trim()) {
    showAlert('请填写联系电话', 'error');
    return
  }
  try {
    await submitLandlordApplication({realName: applyForm.realName.trim(), phone: applyForm.phone.trim()})
    showAlert('入驻申请已提交，请等待管理员审核')
    await loadApplication()
  } catch (e) {
    showAlert(e.response?.data?.message || '提交失败', 'error')
  }
}

async function submitIdentity() {
  if (!identityForm.realName.trim()) {
    showAlert('请填写真实姓名', 'error');
    return
  }
  if (!/^\d{17}[\dXx]$/.test(identityForm.idCardNo.trim())) {
    showAlert('请输入18位有效身份证号', 'error');
    return
  }
  try {
    await submitIdentityVerification({realName: identityForm.realName.trim(), idCardNo: identityForm.idCardNo.trim()})
    showAlert('实名认证申请已提交，请等待管理员审核')
    await loadApplication()
  } catch (e) {
    showAlert(e.response?.data?.message || '提交失败', 'error')
  }
}

async function handleSearch(params) { searchParams.value = params; page.value = 1; await loadHouses() }
async function handleReset() { searchParams.value = {}; page.value = 1; await loadHouses() }
async function onPageChange(p) { page.value = p; await loadHouses() }

function viewDetail(id) { router.push(`/house/${id}`) }
function bookHouse(id) { router.push(`/house/${id}?action=book`) }

async function toggleFav(houseId) {
  if (favStore.isFavorited(houseId)) await removeFav(houseId)
  else {
    try {
      await favStore.add(houseId)
      showAlert('已收藏')
      await loadHouses()
    } catch (e) {
      showAlert(e.response?.data?.message || '收藏失败', 'error')
    }
  }
}

async function removeFav(houseId) {
  await favStore.remove(houseId)
  showAlert('已取消收藏')
  await loadHouses()
}

async function handleCancelAppointment(id) {
  askConfirm('取消预约', '确认取消这条看房预约吗？', async () => {
    try {
      await aptStore.cancel(id)
      await aptStore.fetchAppointments()
      showAlert('预约已取消')
    } catch (e) {
      showAlert(e.response?.data?.message || '取消预约失败', 'error')
    }
  })
}
async function handleDeleteAppointment(id) {
  askConfirm('删除记录', '删除后无法恢复，确认继续吗？', async () => {
    try {
      await aptStore.remove(id)
      await aptStore.fetchAppointments()
      showAlert('记录已删除')
    } catch (e) {
      showAlert(e.response?.data?.message || '删除记录失败', 'error')
    }
  })
}

async function openFlow(apt) {
  flowAppointment.value = apt
  flowRecords.value = []
  showFlow.value = true
  try {
    const res = await aptStore.fetchFlow(apt.id)
    flowRecords.value = res?.data?.flows || []
  } catch (e) { /* ignore */
  }
}

function handleNotificationClick(n) {
  if (n.relatedType === 'APPOINTMENT') activeTab.value = 'appointments'
  else if (['LANDLORD_APPROVED', 'LANDLORD_REJECTED', 'IDENTITY_APPROVED', 'IDENTITY_REJECTED'].includes(n.type)) {
    activeTab.value = 'landlord'
    loadApplication()
  }
}

async function handleChangePassword() {
  if (!passwordForm.oldPassword) {
    showAlert('请输入旧密码', 'error')
    return
  }
  if (!passwordForm.newPassword) {
    showAlert('请输入新密码', 'error')
    return
  }
  if (passwordForm.newPassword.length < 6) {
    showAlert('新密码长度不能少于6位', 'error')
    return
  }
  if (passwordForm.newPassword !== passwordForm.confirmNewPassword) {
    showAlert('两次输入的新密码不一致', 'error')
    return
  }
  if (passwordForm.newPassword === passwordForm.oldPassword) {
    showAlert('新密码不能与旧密码相同', 'error')
    return
  }
  try {
    await changePassword(user.value.id, passwordForm.oldPassword, passwordForm.newPassword)
    showAlert('密码修改成功')
    showProfile.value = false
    passwordForm.oldPassword = ''
    passwordForm.newPassword = ''
    passwordForm.confirmNewPassword = ''
  } catch (e) {
    showAlert(e.response?.data?.message || '密码修改失败', 'error')
  }
}

async function handleSaveNickname() {
  if (!profileForm.nickname.trim()) {
    showAlert('昵称不能为空', 'error')
    return
  }
  try {
    const res = await updateNickname(profileForm.nickname.trim())
    const updated = res.data?.data?.user || {}
    authStore.updateUser(updated)
    showAlert('昵称已更新')
  } catch (e) {
    showAlert(e.response?.data?.message || '昵称更新失败', 'error')
  }
}

async function handleAvatarChange(event) {
  const file = event.target.files?.[0]
  event.target.value = ''
  if (!file) return
  try {
    const res = await uploadAvatar(file)
    const updated = res.data?.data?.user || {}
    authStore.updateUser(updated)
    showAlert('头像已更新')
  } catch (e) {
    showAlert(e.response?.data?.message || '头像上传失败', 'error')
  }
}

function handleIncomingChat(msg) {
  const sender = msg?.fromName || '房东'
  const text = (msg?.content || '').slice(0, 36)
  showAlert(`收到来自「${sender}」的新消息：${text}`, 'info', 4500)
}

function handleLogout() {
  disconnect()
  authStore.logout()
  router.push('/login')
}

watch(notification, (n) => {
  if (n) {
    showAlert(`${n.title || '新通知'}: ${n.message || ''}`)
    aptStore.fetchAppointments()
    loadNotifUnread()
    notificationCenterRef.value?.load()
    if (n.type?.startsWith('LANDLORD_') || n.type?.startsWith('IDENTITY_')) {
      loadApplication()
    }
  }
})
watch(activeTab, (tab) => {
  if (tab === 'appointments') aptStore.fetchAppointments()
  if (tab === 'favorites') favStore.fetchFavorites()
  if (tab === 'landlord') loadApplication()
  if (tab === 'notifications') notificationCenterRef.value?.load()
})

onMounted(async () => {
  if (!authStore.isLoggedIn) {
    router.push('/login')
    return
  }
  await Promise.all([loadHouses(), loadApplication(), loadNotifUnread(), aptStore.fetchAppointments()])
  connect()
})
</script>

<style scoped>
.tenant-page { min-height: 100vh; background: var(--bg); }
.container { max-width: 1200px; margin: 0 auto; padding: 24px; }
.tab-content { animation: fadeIn 0.25s ease; }

.badge {
  display: inline-block;
  min-width: 18px;
  height: 18px;
  padding: 0 5px;
  border-radius: 999px;
  background: #ef4444;
  color: #fff;
  font-size: 11px;
  font-weight: 700;
  line-height: 18px;
  text-align: center;
  margin-left: 4px;
}

.landlord-apply-card {
  background: rgba(255, 255, 255, 0.92);
  border: 1px solid rgba(255, 255, 255, 0.8);
  border-radius: 20px;
  padding: 28px;
  box-shadow: 0 16px 44px rgba(15, 23, 42, 0.1);
  max-width: 640px;
  margin: 0 auto;
}

.landlord-apply-card h3 {
  font-size: 22px;
  font-weight: 800;
}

.apply-sub {
  color: #6b7280;
  font-size: 13px;
  margin: 8px 0 18px;
}

.apply-empty {
  color: #6b7280;
  font-size: 14px;
  margin-bottom: 12px;
}

.status-banner {
  border-radius: 12px;
  padding: 12px 16px;
  font-size: 13px;
  margin-bottom: 16px;
}

.status-banner.success {
  background: #ecfdf5;
  border: 1px solid #a7f3d0;
  color: #047857;
}

.status-banner.warn {
  background: #fffbeb;
  border: 1px solid #fde68a;
  color: #b45309;
}

.status-banner.danger {
  background: #fef2f2;
  border: 1px solid #fecaca;
  color: #b91c1c;
}

.verify-card {
  margin-top: 20px;
  border-top: 1px dashed var(--border);
  padding-top: 18px;
}

.verify-title {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 12px;
  font-weight: 700;
}

.verify-title .verified {
  color: #059669;
}

.verify-title .unverified {
  color: #d97706;
}

.required {
  color: var(--danger);
}

.tenant-hero {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 24px;
  margin-bottom: 22px;
  padding: 30px 34px;
  border-radius: 20px;
  color: #fff;
  background: linear-gradient(90deg, rgba(11, 31, 63, 0.9), rgba(91, 33, 182, 0.72)),
  url('/backgrounds/tenant-hero.png') center / cover no-repeat;
  box-shadow: 0 22px 54px rgba(11, 31, 63, 0.24);
  overflow: hidden;
}

.tenant-hero::after {
  content: "";
  position: absolute;
  inset: -40%;
  background: conic-gradient(from 210deg at 50% 50%, rgba(103, 232, 249, 0.16), transparent 28%, rgba(236, 72, 153, 0.13) 52%, transparent 78%);
  animation: aurora-drift 16s ease-in-out infinite alternate;
}

.tenant-hero-copy,
.tenant-hero-stats {
  position: relative;
  z-index: 1;
}

.tenant-hero .kicker {
  font-size: 11px;
  font-weight: 800;
  letter-spacing: 3px;
  color: #67e8f9;
  margin-bottom: 6px;
}

.tenant-hero h1 {
  font-size: 30px;
  font-weight: 800;
  margin-bottom: 6px;
  letter-spacing: 0;
}

.tenant-hero-copy p:last-child {
  font-size: 13px;
  color: rgba(255, 255, 255, 0.7);
}

.tenant-hero-stats {
  display: flex;
  gap: 26px;
}

.tenant-hero-stats strong {
  display: block;
  font-size: 28px;
  font-weight: 800;
}

.tenant-hero-stats span {
  font-size: 12px;
  color: rgba(255, 255, 255, 0.66);
}

/* House grid */
.house-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(340px, 1fr));
  gap: 20px;
  margin-top: 20px;
}

/* Action buttons */
.btn-icon {
  width: 34px; height: 34px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  border: 1px solid var(--border);
  border-radius: var(--radius-sm);
  background: #fff;
  color: var(--text-muted);
  cursor: pointer;
  transition: all var(--transition);
}
.btn-icon:hover { border-color: #ff4d4f; color: #ff4d4f; }
.btn-icon.favorited {
  background: #fff2f0;
  border-color: #ff4d4f;
  color: #ff4d4f;
}

/* Loading skeleton */
.loading-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(340px, 1fr));
  gap: 20px;
  margin-top: 20px;
}
.skeleton-card {
  background: var(--bg-white);
  border-radius: var(--radius);
  overflow: hidden;
  box-shadow: var(--shadow-sm);
}
.skeleton-img {
  height: 200px;
  background: linear-gradient(90deg, #f0f0f0 25%, #e8e8e8 50%, #f0f0f0 75%);
  background-size: 200% 100%;
  animation: shimmer 1.5s infinite;
}
.skeleton-body { padding: 16px; }
.skeleton-line {
  height: 14px;
  border-radius: 4px;
  background: linear-gradient(90deg, #f0f0f0 25%, #e8e8e8 50%, #f0f0f0 75%);
  background-size: 200% 100%;
  animation: shimmer 1.5s infinite;
  margin-bottom: 10px;
}
.skeleton-line:last-child { margin-bottom: 0; }
.w-70 { width: 70%; }
.w-60 { width: 60%; }
.w-40 { width: 40%; }

/* Empty state */
.empty-state {
  text-align: center;
  padding: 60px 20px;
  color: var(--text-muted);
}
.empty-icon {
  font-size: 48px;
  display: block;
  margin-bottom: 16px;
}
.empty-state p {
  font-size: 15px;
  margin-bottom: 20px;
}

/* Modal button */
.btn-block {
  width: 100%;
  padding: 12px;
  margin-top: 16px;
}

.avatar-block {
  display: flex;
  align-items: center;
  gap: 14px;
  margin-bottom: 16px;
}

.avatar-block img {
  width: 72px;
  height: 72px;
  border-radius: 50%;
  object-fit: cover;
  border: 2px solid var(--border);
}

@keyframes aurora-drift {
  0% {
    transform: translate3d(-4%, -3%, 0) rotate(0deg) scale(1);
  }
  50% {
    transform: translate3d(5%, 4%, 0) rotate(8deg) scale(1.1);
  }
  100% {
    transform: translate3d(-4%, -3%, 0) rotate(0deg) scale(1);
  }
}

@media (max-width: 768px) {
  .container { padding: 16px; }
  .house-grid { grid-template-columns: 1fr; }

  .tenant-hero {
    flex-direction: column;
    align-items: flex-start;
    padding: 24px 20px;
  }

  .tenant-hero-stats {
    width: 100%;
    justify-content: space-between;
    gap: 12px;
  }

  .tenant-hero-stats strong {
    font-size: 22px;
  }
}
</style>
