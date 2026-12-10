<template>
  <div class="detail-page">
    <AppHeader :username="user?.nickname || user?.username" :role="user?.role"
               :avatar="user?.avatarBase64 || user?.avatar || '/uploads/avatars/default.png'" @logout="handleLogout">
      <template #nav>
        <a href="#" @click.prevent="goBack">&larr; 返回</a>
      </template>
    </AppHeader>

    <div class="container" v-if="house">
      <!-- Breadcrumb -->
      <div class="breadcrumb" v-reveal>
        <RouterLink to="/">首页</RouterLink>
        <span class="sep">/</span>
        <span>{{ house.type }}</span>
        <span class="sep">/</span>
        <span class="current">{{ house.title }}</span>
      </div>

      <div class="detail-layout">
        <!-- Gallery -->
        <div class="detail-gallery" v-reveal="{ delay: 80 }">
          <ImageGallery :images="imageList" />
        </div>

        <!-- Info -->
        <div class="detail-info" v-reveal="{ delay: 160 }">
          <h2 class="house-title">{{ house.title }}</h2>
          <div class="house-price">{{ formatPrice(house.price) }}</div>
          <div class="detail-spec-grid">
            <div><span>户型</span><strong>{{ house.layout || house.type || '未分类' }}</strong></div>
            <div><span>面积</span><strong>{{ house.area }}㎡</strong></div>
            <div><span>朝向</span><strong>{{ house.orientation }}</strong></div>
            <div><span>装修</span><strong>{{ house.decoration }}</strong></div>
            <div><span>楼层</span><strong>{{ floorText }}</strong></div>
            <div><span>押金</span><strong>{{ house.deposit || '面议' }}</strong></div>
            <div><span>电梯</span><strong>{{ Number(house.hasElevator) === 1 ? '有' : '无' }}</strong></div>
            <div><span>地铁</span><strong>{{ house.subwayDistance || '暂无信息' }}</strong></div>
            <div><span>入住</span><strong>{{ house.moveInType || '随时入住' }}</strong></div>
            <div><span>状态</span><strong>{{ house.rentStatus || '随时入住' }}</strong></div>
          </div>

          <div class="house-description">
            <h4>房源描述</h4>
            <p>{{ house.description || '暂无描述' }}</p>
          </div>

          <div class="house-actions" v-if="!isOwnHouse">
            <button class="btn btn-lg btn-accent" @click="bookHouse">预约看房</button>
            <button
              class="btn btn-lg"
              :class="isFav ? 'btn-fav-active' : 'btn-fav'"
              @click="toggleFavorite"
            >
              <svg width="16" height="16" viewBox="0 0 24 24" :fill="isFav ? 'currentColor' : 'none'" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M20.84 4.61a5.5 5.5 0 0 0-7.78 0L12 5.67l-1.06-1.06a5.5 5.5 0 0 0-7.78 7.78l1.06 1.06L12 21.23l7.78-7.78 1.06-1.06a5.5 5.5 0 0 0 0-7.78z"/></svg>
              {{ isFav ? '已收藏' : '收藏' }}
            </button>
          </div>
          <div class="house-actions" v-else>
            <button class="btn btn-lg btn-outline" @click="goBack">这是您发布的房源，返回工作台管理</button>
          </div>
        </div>
      </div>

      <section class="section-card" v-if="categoryGroups.length" v-reveal>
        <div class="section-title">
          <h3>房源图片</h3>
          <span>共 {{ allImages.length }} 张</span>
        </div>
        <div class="category-groups">
          <section v-for="group in categoryGroups" :key="group.key" class="category-group">
            <header class="category-group-head">
              <strong>{{ group.label }}</strong>
              <span>{{ group.images.length }} 张</span>
            </header>
            <div class="category-thumbs">
              <button v-for="image in group.images" :key="image.id" class="thumb-btn"
                      @click="openLightbox(image.imageUrl)">
                <img :src="image.imageUrl" :alt="group.label"/>
              </button>
            </div>
          </section>
        </div>
      </section>

      <!-- Landlord Info -->
      <div class="landlord-section" v-if="house.landlordId" v-reveal="{ delay: 120 }">
        <h3>房东信息</h3>
        <div class="landlord-card">
          <div class="landlord-avatar">🏠</div>
          <div>
            <div class="landlord-name">{{ house.landlord?.nickname || house.landlord?.username || '房东' }}</div>
            <div class="landlord-sub">
              <span v-if="Number(house.landlord?.realNameVerified) === 1" class="verified-badge">已实名</span>
              <span v-else class="unverified-badge">未实名</span>
            </div>
          </div>
          <div class="landlord-actions">
            <button class="btn btn-sm" @click="showPhone = true">打电话</button>
            <button v-if="!isOwnHouse" class="btn btn-sm btn-accent" @click="openChat">在线聊</button>
          </div>
        </div>
      </div>
    </div>

    <!-- Loading state -->
    <div class="container loading-container" v-else-if="!loadFailed">
      <div class="skeleton-detail">
        <div class="skeleton-gallery"></div>
        <div class="skeleton-info">
          <div class="skeleton-line w-60" style="height:28px"></div>
          <div class="skeleton-line w-30" style="height:36px"></div>
          <div class="skeleton-line w-80"></div>
          <div class="skeleton-line w-100"></div>
          <div class="skeleton-line w-50"></div>
        </div>
      </div>
    </div>

    <!-- Not found state -->
    <div class="container loading-container" v-else>
      <div class="house-notfound">
        <span class="notfound-icon">🏚️</span>
        <p>房源不存在或已下架</p>
        <button class="btn btn-outline" @click="router.push('/')">返回首页</button>
      </div>
    </div>

    <!-- Booking Modal -->
    <AppModal :visible="showBookModal" title="预约看房" @close="showBookModal = false">
      <div class="form-group"><label>预约日期</label><input v-model="bookForm.date" type="date" required /></div>
      <div class="form-group"><label>预约时间</label><input v-model="bookForm.time" type="time" required /></div>
      <div class="form-group"><label>见面地点</label><input v-model="bookForm.location" required placeholder="请输入见面地点" /></div>
      <div class="form-group"><label>留言</label><textarea v-model="bookForm.notes" rows="3" placeholder="给房东留言（可选）"></textarea></div>
      <p v-if="bookingError" class="booking-error">{{ bookingError }}</p>
      <button class="btn btn-block" :disabled="bookingLoading" @click="submitBooking">
        {{ bookingLoading ? '正在提交...' : '提交预约' }}
      </button>
    </AppModal>

    <AppModal :visible="showPhone" title="房东电话" @close="showPhone = false">
      <div class="phone-result">
        <span>{{ house.landlord?.nickname || house.landlord?.username || '房东' }}</span>
        <strong>{{ house.landlord?.phone || '暂未公开电话' }}</strong>
      </div>
      <button class="btn btn-block" @click="showPhone = false">关闭</button>
    </AppModal>

    <AppAlert :visible="!!alertMsg" :message="alertMsg" :type="alertType" @close="alertMsg = ''" />

    <ChatPanel
        :current-user-id="Number(user.id) || 0"
        :current-user-name="user.nickname || user.username || '我'"
        :house-id="Number(house?.id) || null"
        :house-title="house?.title || ''"
        :partner-id="Number(house?.landlord?.id) || 0"
        :partner-name="house?.landlord?.nickname || house?.landlord?.username"
        :visible="showChat"
        @close="showChat = false"
        @incoming="handleIncomingChat"
        @error="msg => showAlert(msg, 'error')"
    />

    <div v-if="lightboxImage" class="lightbox" @click="lightboxImage = ''">
      <img :src="lightboxImage" alt="房源大图"/>
      <span class="lightbox-close">关闭</span>
    </div>
  </div>
</template>

<script setup>
import {computed, onMounted, reactive, ref} from 'vue'
import {useRoute, useRouter} from 'vue-router'
import {useHouseStore} from '../stores/houses'
import {useFavoriteStore} from '../stores/favorites'
import {useAppointmentStore} from '../stores/appointments'
import {useAuthStore} from '../stores/auth'
import AppHeader from '../components/AppHeader.vue'
import ImageGallery from '../components/ImageGallery.vue'
import ChatPanel from '../components/ChatPanel.vue'
import AppModal from '../components/AppModal.vue'
import AppAlert from '../components/AppAlert.vue'
import {useAuth} from '../composables/useAuth'
import {useAlert} from '../composables/useAlert'
import {formatPrice} from '../composables/useFormat'

const route = useRoute()

const router = useRouter()
const houseStore = useHouseStore()
const favStore = useFavoriteStore()
const aptStore = useAppointmentStore()
const authStore = useAuthStore()

const {handleLogout: doLogout} = useAuth()
const user = computed(() => authStore.user || {})
const isLoggedIn = computed(() => authStore.isLoggedIn)

const house = ref(null)
const loadFailed = ref(false)
const isFav = ref(false)
const isOwnHouse = computed(() => house.value && user.value.id && Number(house.value.landlordId) === Number(user.value.id))
const showBookModal = ref(false)
const showPhone = ref(false)
const showChat = ref(false)
const bookingError = ref('')
const bookingLoading = ref(false)
const {alertMsg, alertType, showAlert} = useAlert()

const bookForm = reactive({ date: '', time: '', location: '', notes: '', requestId: '' })

const allImages = computed(() => house.value?.images || [])
const imageList = computed(() => {
  const covers = allImages.value.filter(image => Number(image.isCover) === 1)
  const source = covers.length ? covers : allImages.value
  return source.map(img => typeof img === 'string' ? img : img.imageUrl).filter(Boolean)
})
const floorText = computed(() => {
  const current = house.value?.floor
  const total = house.value?.totalFloors
  if (current && total) return `${current}/${total}层`
  if (current) return `${current}层`
  return '楼层待定'
})
const categoryGroups = computed(() => {
  const types = [
    {key: 'LIVING_ROOM', label: '客厅'},
    {key: 'BEDROOM', label: '卧室'},
    {key: 'KITCHEN', label: '厨房'},
    {key: 'BATHROOM', label: '卫生间'},
    {key: 'BALCONY', label: '阳台'},
    {key: 'DINING_ROOM', label: '餐厅'},
    {key: 'STUDY', label: '书房'},
    {key: 'FLOOR_PLAN', label: '户型图'},
    {key: 'OTHER', label: '其他'}
  ]
  return types
      .map(type => ({
        ...type,
        images: allImages.value.filter(image => image.imageType === type.key)
      }))
      .filter(group => group.images.length)
})
const lightboxImage = ref('')

function openLightbox(url) {
  lightboxImage.value = url
}

function goBack() {
  const role = user.value?.role?.toLowerCase()
  if (role === 'tenant') router.push('/tenant')
  else if (role === 'landlord') router.push('/landlord')
  else if (role === 'admin') router.push('/admin')
  else router.push('/')
}

function generateRequestId() {
  if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
    return crypto.randomUUID()
  }
  return `req-${Date.now()}-${Math.random().toString(36).slice(2, 10)}`
}

function handleIncomingChat(msg) {
  const sender = msg?.fromName || '用户'
  const text = (msg?.content || '').slice(0, 36)
  showAlert(`收到来自「${sender}」的新消息：${text}`, 'info', 4500)
}

function openChat() {
  if (!isLoggedIn.value) {
    router.push('/login')
    return
  }
  showChat.value = true
}

async function toggleFavorite() {
  if (!isLoggedIn.value) {
    router.push('/login');
    return
  }
  if (isFav.value) {
    await favStore.remove(house.value.id)
    isFav.value = false
    showAlert('已取消收藏')
  } else {
    try {
      await favStore.add(house.value.id)
      isFav.value = true
      showAlert('已收藏')
    } catch (e) {
      showAlert(e.response?.data?.message || '收藏失败', 'error')
    }
  }
}

function bookHouse() {
  if (!isLoggedIn.value) {
    router.push('/login');
    return
  }
  bookingError.value = ''
  bookForm.requestId = generateRequestId()
  showBookModal.value = true
}

async function submitBooking() {
  if (!bookForm.date || !bookForm.time || !bookForm.location) {
    bookingError.value = '请填写完整的预约时间和地点'
    return
  }
  const appointmentTime = new Date(`${bookForm.date}T${bookForm.time}:00`)
  if (Number.isNaN(appointmentTime.getTime()) || appointmentTime.getTime() <= Date.now()) {
    bookingError.value = '预约时间必须晚于当前时间'
    return
  }
  bookingError.value = ''
  bookingLoading.value = true
  try {
    await aptStore.addAppointment({
      houseId: house.value.id,
      tenantId: user.value.id,
      landlordId: house.value.landlordId,
      time: `${bookForm.date} ${bookForm.time}`,
      location: bookForm.location,
      notes: bookForm.notes,
      status: 'pending',
      requestId: bookForm.requestId
    })
    showAlert('预约申请已提交')
    showBookModal.value = false
    Object.assign(bookForm, { date: '', time: '', location: '', notes: '', requestId: '' })
  } catch (e) {
    bookingError.value = e.response?.data?.message || '预约失败，请稍后重试'
  } finally {
    bookingLoading.value = false
  }
}

function handleLogout() {
  doLogout()
}

onMounted(async () => {
  const id = route.params.id
  if (!id) {
    loadFailed.value = true
    return
  }
  try {
    const res = await houseStore.fetchHouseById(id)
    if (res.success) {
      house.value = res.data.house
    } else {
      loadFailed.value = true
    }
  } catch (e) {
    loadFailed.value = true
  }

  if (isLoggedIn.value && user.value.id && house.value && !isOwnHouse.value) {
    try {
      const checkRes = await favStore.check(id)
      isFav.value = checkRes.data?.favorited || false
    } catch (e) { /* ignore */
    }
  }

  if (route.query.action === 'book') {
    if (!isLoggedIn.value) {
      router.push('/login')
    } else if (!loadFailed.value && !isOwnHouse.value) {
      bookingError.value = ''
      bookForm.requestId = generateRequestId()
      showBookModal.value = true
    }
  }
})
</script>

<style scoped>
.detail-page {
  min-height: 100vh;
  background: radial-gradient(900px 460px at 88% -4%, rgba(139, 92, 246, 0.1), transparent 58%),
  radial-gradient(900px 460px at 2% 4%, rgba(6, 182, 212, 0.1), transparent 55%),
  #f4f7fc;
}
.container { max-width: 1200px; margin: 0 auto; padding: 24px; }

/* Breadcrumb */
.breadcrumb { margin-bottom: 20px; font-size: 13px; color: var(--text-muted); }
.breadcrumb a { color: var(--text-secondary); }
.breadcrumb a:hover { color: var(--primary); }
.breadcrumb .sep { margin: 0 8px; }
.breadcrumb .current { color: var(--text); font-weight: 500; }

/* Detail layout */
.detail-layout {
  display: flex;
  gap: 30px;
  flex-wrap: wrap;
  align-items: flex-start;
}
.detail-gallery { flex: 1; min-width: 480px; }
.detail-info {
  flex: 1; min-width: 340px;
  background: rgba(255, 255, 255, 0.9);
  border: 1px solid rgba(255, 255, 255, 0.8);
  border-radius: 20px;
  padding: 32px;
  box-shadow: 0 20px 50px rgba(15, 23, 42, 0.12);
  backdrop-filter: blur(14px);
}

.house-title {
  font-size: 26px;
  font-weight: 800;
  color: var(--text);
  margin-bottom: 12px;
  line-height: 1.3;
}
.house-price {
  font-size: 32px;
  font-weight: 800;
  background: linear-gradient(135deg, #ff6b35, #f43f5e);
  -webkit-background-clip: text;
  background-clip: text;
  -webkit-text-fill-color: transparent;
  color: transparent;
  margin-bottom: 20px;
}

.detail-spec-grid {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 12px;
  margin-bottom: 24px;
}

.detail-spec-grid div {
  background: #f8fafc;
  border: 1px solid #eef2f7;
  border-radius: 12px;
  padding: 10px 12px;
}

.detail-spec-grid span {
  display: block;
  font-size: 12px;
  color: var(--text-muted);
  margin-bottom: 4px;
}

.detail-spec-grid strong {
  font-size: 14px;
  color: var(--text);
  font-weight: 700;
}

.house-description {
  padding-top: 20px;
  border-top: 1px solid var(--border);
  background: #f8fafc;
  border-radius: 14px;
  padding: 18px;
  border: 1px solid #eef2f7;
}
.house-description h4 {
  font-size: 16px;
  font-weight: 600;
  color: var(--text);
  margin-bottom: 10px;
}
.house-description p {
  color: var(--text-secondary);
  line-height: 1.8;
  font-size: 14px;
}

.house-actions {
  display: flex;
  gap: 12px;
  margin-top: 28px;
}
.house-actions .btn-lg { padding: 12px 28px; font-size: 15px; }

.house-actions .btn-lg:first-child {
  background: linear-gradient(135deg, #ff6b35, #f43f5e);
  box-shadow: 0 12px 26px rgba(244, 63, 94, 0.3);
}

.btn-fav {
  background: #fff;
  color: var(--text-secondary);
  border: 1px solid var(--border);
  display: inline-flex;
  align-items: center;
  gap: 6px;
}
.btn-fav:hover { border-color: #ff4d4f; color: #ff4d4f; }
.btn-fav-active {
  background: #fff2f0;
  color: #ff4d4f;
  border: 1px solid #ff4d4f;
  display: inline-flex;
  align-items: center;
  gap: 6px;
}
.btn-fav-active:hover { background: #ff4d4f; color: #fff; }

/* Landlord section */
.landlord-section {
  background: rgba(255, 255, 255, 0.9);
  border: 1px solid rgba(255, 255, 255, 0.8);
  border-radius: 18px;
  padding: 24px;
  margin-top: 20px;
  box-shadow: 0 14px 40px rgba(15, 23, 42, 0.08);
}
.landlord-section h3 {
  font-size: 16px;
  font-weight: 600;
  color: var(--text);
  margin-bottom: 16px;
}
.landlord-card {
  display: flex;
  align-items: center;
  gap: 14px;
}
.landlord-avatar {
  width: 48px; height: 48px;
  border-radius: 50%;
  background: linear-gradient(135deg, #1677ff, #06b6d4);
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 22px;
}
.landlord-name { font-size: 15px; font-weight: 600; color: var(--text); }
.landlord-sub { font-size: 12px; color: var(--text-muted); margin-top: 2px; }

.landlord-sub span {
  margin-right: 10px;
}

.verified-badge {
  color: #059669;
  background: #ecfdf5;
  border: 1px solid #a7f3d0;
  border-radius: 999px;
  padding: 2px 9px;
}

.unverified-badge {
  color: #d97706;
  background: #fffbeb;
  border: 1px solid #fde68a;
  border-radius: 999px;
  padding: 2px 9px;
}

.landlord-actions {
  margin-left: auto;
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}

.phone-result {
  text-align: center;
  padding: 18px 0;
}

.phone-result span {
  display: block;
  color: var(--text-muted);
  margin-bottom: 8px;
}

.phone-result strong {
  font-size: 24px;
  color: var(--text);
  letter-spacing: 1px;
}

.section-card {
  margin-top: 20px;
  background: rgba(255, 255, 255, 0.92);
  border: 1px solid rgba(255, 255, 255, 0.8);
  border-radius: 20px;
  padding: 24px;
  box-shadow: 0 14px 40px rgba(15, 23, 42, 0.08);
}

.section-title {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 18px;
}

.section-title h3 {
  font-size: 20px;
  font-weight: 800;
  color: var(--text);
}

.section-title span {
  color: var(--text-muted);
  font-size: 13px;
}

.category-groups {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.category-group-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 10px;
  margin-bottom: 10px;
}

.category-group-head strong {
  font-size: 15px;
  color: var(--text);
}

.category-group-head span {
  color: var(--text-muted);
  font-size: 12px;
}

.category-thumbs {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(140px, 1fr));
  gap: 10px;
}

.thumb-btn {
  padding: 0;
  border: 1px solid var(--border);
  border-radius: 12px;
  overflow: hidden;
  cursor: pointer;
  background: #f8fafc;
}

.thumb-btn img {
  width: 100%;
  aspect-ratio: 16 / 10;
  object-fit: cover;
  display: block;
  transition: transform 0.3s ease;
}

.thumb-btn:hover img {
  transform: scale(1.06);
}

.lightbox {
  position: fixed;
  inset: 0;
  z-index: 999;
  background: rgba(0, 0, 0, 0.78);
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 24px;
}

.lightbox img {
  max-width: min(1000px, 92vw);
  max-height: 86vh;
  object-fit: contain;
  border-radius: 12px;
}

.lightbox-close {
  position: absolute;
  top: 24px;
  right: 24px;
  color: #fff;
  background: rgba(0, 0, 0, 0.5);
  border-radius: 999px;
  padding: 8px 14px;
  cursor: pointer;
}

/* Modal */
.btn-block { width: 100%; padding: 12px; margin-top: 16px; }

.booking-error {
  margin-top: 10px;
  padding: 10px 12px;
  border-radius: var(--radius-sm);
  background: #fff2f0;
  border: 1px solid #ffa39e;
  color: #cf1322;
  font-size: 13px;
}

.btn-block {
  background: linear-gradient(135deg, #1677ff, #06b6d4);
  border-radius: 11px;
}

/* Loading skeleton */
.loading-container { padding-top: 40px; }
.skeleton-detail { display: flex; gap: 30px; flex-wrap: wrap; }
.skeleton-gallery {
  flex: 1; min-width: 480px; min-height: 400px;
  border-radius: var(--radius);
  background: linear-gradient(90deg, #f0f0f0 25%, #e8e8e8 50%, #f0f0f0 75%);
  background-size: 200% 100%;
  animation: shimmer 1.5s infinite;
}
.skeleton-info { flex: 1; min-width: 300px; }
.skeleton-line {
  height: 14px;
  border-radius: 4px;
  background: linear-gradient(90deg, #f0f0f0 25%, #e8e8e8 50%, #f0f0f0 75%);
  background-size: 200% 100%;
  animation: shimmer 1.5s infinite;
  margin-bottom: 14px;
}
.w-30 { width: 30%; }
.w-50 { width: 50%; }
.w-60 { width: 60%; }
.w-80 { width: 80%; }
.w-100 { width: 100%; }

@media (max-width: 768px) {
  .detail-layout { flex-direction: column; }
  .detail-gallery { min-width: auto; }
  .detail-info { min-width: auto; padding: 20px; }
  .house-price { font-size: 24px; }
  .house-actions { flex-direction: column; }
  .house-actions .btn { width: 100%; justify-content: center; }
  .skeleton-gallery { min-width: auto; min-height: 280px; }

  .detail-spec-grid {
    grid-template-columns: 1fr;
  }

  .landlord-actions {
    margin-left: 0;
    width: 100%;
  }
}

.house-notfound {
  text-align: center;
  padding: 80px 20px;
  color: var(--text-muted);
}

.notfound-icon {
  font-size: 56px;
  display: block;
  margin-bottom: 16px;
}

.house-notfound p {
  font-size: 16px;
  margin-bottom: 20px;
}
</style>
