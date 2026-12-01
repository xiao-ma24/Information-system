import dayjs from 'dayjs'
import {
  ACTIVITY_STATUS,
  ACTIVITY_TYPE,
  ACTIVITY_TYPE_LABEL,
  HOBBY_TAGS,
  MAX_HOBBY_TAGS,
  ROLE,
} from '../constants'
import { createSeedData } from './seed'

const DB_KEY = 'club_demo_db_v2'
const AUTH_KEY = 'club_demo_user_id'

function clone(value) {
  return structuredClone(value)
}

function getDb() {
  const saved = localStorage.getItem(DB_KEY)
  if (saved) {
    try {
      const db = JSON.parse(saved)
      if (!Array.isArray(db.user_hobby_tags)) {
        db.user_hobby_tags = []
      }
      if (!Array.isArray(db.sports_activity_ratings)) {
        db.sports_activity_ratings = []
      }
      if (!Array.isArray(db.volunteer_hour_likes)) {
        db.volunteer_hour_likes = []
      }
      if (!Array.isArray(db.activity_plaza_posts)) {
        db.activity_plaza_posts = []
      }
      if (!Array.isArray(db.activity_plaza_replies)) {
        db.activity_plaza_replies = []
      }
      if (!Array.isArray(db.activity_plaza_post_likes)) {
        db.activity_plaza_post_likes = []
      }
      return db
    } catch {
      localStorage.removeItem(DB_KEY)
    }
  }
  const seed = createSeedData()
  localStorage.setItem(DB_KEY, JSON.stringify(seed))
  return seed
}

function saveDb(db) {
  localStorage.setItem(DB_KEY, JSON.stringify(db))
}

function managedClubs(db, studentId) {
  return db.clubs.filter(
    (club) =>
      club.leader_id === studentId &&
      ['active', 'cancelling'].includes(club.status),
  )
}

function hasClubResponsibility(db, user) {
  return (
    user?.role_code === ROLE.STUDENT
    && managedClubs(db, user.student_id).length > 0
  )
}

function publicUser(db, user) {
  if (!user) return null
  const { password, ...safeUser } = user
  const hobbyTags =
    user.role_code === ROLE.ADMIN
      ? []
      : db.user_hobby_tags
          .filter((item) => item.student_id === user.student_id)
          .sort((a, b) => Number(a.sort_no) - Number(b.sort_no))
          .map((item) => item.tag_code)
  return {
    ...safeUser,
    managed_club_count: managedClubs(db, user.student_id).length,
    hobby_tags: hobbyTags,
    hobby_profile_complete:
      user.role_code === ROLE.ADMIN || hobbyTags.length > 0,
  }
}

function currentUser(db) {
  const userId = localStorage.getItem(AUTH_KEY)
  const user = db.users.find((item) => item.student_id === userId)
  if (!user) throw new Error('登录状态已失效，请重新选择演示身份')
  return user
}

function requireRole(user, roles) {
  if (!roles.includes(user.role_code)) {
    throw new Error('当前身份没有执行该操作的权限')
  }
}

function findActivity(db, type, id) {
  const activity = db.activities.find(
    (item) =>
      item.activity_type === type && Number(item.activity_id) === Number(id),
  )
  if (!activity) throw new Error('活动不存在或已被删除')
  return activity
}

function findClub(db, id) {
  const club = db.clubs.find((item) => Number(item.club_id) === Number(id))
  if (!club) throw new Error('社团不存在')
  return club
}

function nextId(rows, key) {
  return rows.reduce((max, row) => Math.max(max, Number(row[key]) || 0), 0) + 1
}

function clubMembers(db, clubId, status = 1) {
  return db.club_members.filter(
    (item) =>
      Number(item.club_id) === Number(clubId) &&
      (status === undefined || item.join_status === status),
  )
}

function clubActivityRatings(db, clubId) {
  const activityIds = new Set(
    db.activities
      .filter(
        (activity) =>
          activity.activity_type === ACTIVITY_TYPE.SPORTS &&
          Number(activity.club_id) === Number(clubId) &&
          activity.status === 3,
      )
      .map((activity) => Number(activity.activity_id)),
  )
  return db.sports_activity_ratings.filter((rating) =>
    activityIds.has(Number(rating.activity_id)),
  )
}

function activityRating(db, activityId, studentId) {
  return db.sports_activity_ratings.find(
    (rating) =>
      Number(rating.activity_id) === Number(activityId)
      && rating.student_id === studentId,
  )
}

function activityRatingView(db, activity, viewer) {
  const attended = db.activity_signs.some(
    (item) =>
      Number(item.activity_id) === Number(activity.activity_id)
      && item.student_id === viewer.student_id,
  )
  const ratings = db.sports_activity_ratings.filter(
    (item) => Number(item.activity_id) === Number(activity.activity_id),
  )
  const distribution = [1, 2, 3, 4, 5].map((score) => ({
    score,
    count: ratings.filter((item) => Number(item.score) === score).length,
  }))
  return {
    activity_id: activity.activity_id,
    activity_title: activity.title,
    can_rate:
      viewer.role_code !== ROLE.ADMIN
      && activity.status === 3
      && attended,
    my_rating:
      activityRating(db, activity.activity_id, viewer.student_id) || null,
    rating_count: ratings.length,
    average_score: ratings.length
      ? Number(
          (
            ratings.reduce((sum, item) => sum + Number(item.score), 0)
            / ratings.length
          ).toFixed(1),
        )
      : null,
    distribution,
  }
}

function activityPlazaPostView(db, post, viewer) {
  const author = db.users.find((item) => item.student_id === post.student_id)
  const replies = db.activity_plaza_replies
    .filter((item) => Number(item.post_id) === Number(post.post_id))
    .sort((a, b) =>
      a.create_time.localeCompare(b.create_time)
      || Number(a.reply_id) - Number(b.reply_id),
    )
    .map((reply) => {
      const replyAuthor = db.users.find(
        (item) => item.student_id === reply.student_id,
      )
      return {
        ...reply,
        student_name: replyAuthor?.student_name || '未知学生',
        college_name: replyAuthor?.college_name || '—',
        authored_by_me: reply.student_id === viewer.student_id,
      }
    })
  const likes = db.activity_plaza_post_likes.filter(
    (item) => Number(item.post_id) === Number(post.post_id),
  )
  return {
    ...post,
    student_name: author?.student_name || '未知学生',
    college_name: author?.college_name || '—',
    like_count: likes.length,
    liked_by_me: likes.some((item) => item.student_id === viewer.student_id),
    reply_count: replies.length,
    authored_by_me: post.student_id === viewer.student_id,
    can_like:
      viewer.role_code === ROLE.STUDENT
      && post.student_id !== viewer.student_id,
    can_manage: viewer.role_code === ROLE.ADMIN,
    images: (post.images || []).map((image, index) => ({
      image_id: image.image_id,
      file_name: image.file_name,
      content_type: image.content_type,
      file_size: image.file_size,
      sort_no: index,
      image_url: image.image_url,
    })),
    replies,
  }
}

function decorateClub(db, club, viewer) {
  const leader = db.users.find((item) => item.student_id === club.leader_id)
  const members = clubMembers(db, club.club_id, 1)
  const pendingMembers = clubMembers(db, club.club_id, 0)
  const membership = viewer
    ? db.club_members.find(
        (item) =>
          Number(item.club_id) === Number(club.club_id) &&
          item.student_id === viewer.student_id,
      )
    : null
  const pendingChange = db.pending_club_changes.find(
    (item) => item.club_id === club.club_id && item.audit_result === 0,
  )
  const ratings = clubActivityRatings(db, club.club_id)
  return {
    ...club,
    leader_name: leader?.student_name || '待确定',
    college_name: leader?.college_name || '—',
    leader_phone: leader?.phone || '—',
    leader_hobbies: db.user_hobby_tags
      .filter((item) => item.student_id === club.leader_id)
      .sort((a, b) => Number(a.sort_no) - Number(b.sort_no))
      .map((item) => item.tag_code),
    member_count: members.length,
    pending_member_count: pendingMembers.length,
    membership_status: membership?.join_status ?? null,
    is_manager: viewer?.student_id === club.leader_id,
    pending_change: pendingChange
      ? {
          submit_time: pendingChange.submit_time,
          requested: pendingChange.requested,
        }
      : null,
    rating_count: ratings.length,
    rating_average: ratings.length
      ? Number(
          (
            ratings.reduce((sum, item) => sum + Number(item.score), 0)
            / ratings.length
          ).toFixed(1),
        )
      : null,
  }
}

function registrationsFor(db, activity) {
  return db.registrations.filter(
    (item) =>
      item.activity_type === activity.activity_type &&
      Number(item.activity_id) === Number(activity.activity_id) &&
      item.reg_status !== 2,
  )
}

function decorateActivity(db, activity, viewer) {
  const organizer = db.users.find(
    (item) => item.student_id === activity.organizer_id,
  )
  const club = activity.club_id
    ? db.clubs.find((item) => item.club_id === activity.club_id)
    : null
  const registrations = registrationsFor(db, activity)
  const signed = registrations.filter((item) => item.reg_status === 1)
  const myRegistration = viewer
    ? registrations.find((item) => item.student_id === viewer.student_id)
    : null
  const capacity =
    activity.activity_type === ACTIVITY_TYPE.VOLUNTEER
      ? activity.volunteer_num
      : activity.capacity
  return {
    ...activity,
    activity_type_label: ACTIVITY_TYPE_LABEL[activity.activity_type],
    organizer_name: organizer?.student_name || '未知',
    organizer_college: organizer?.college_name || '—',
    club_name: club?.club_name || '个人发起',
    club_category:
      club?.category
      || (activity.activity_type === ACTIVITY_TYPE.VOLUNTEER ? '公益实践' : null),
    registered_count: registrations.length,
    signed_count: signed.length,
    capacity,
    remaining_count: Math.max(0, capacity - registrations.length),
    is_manager: viewer?.student_id === activity.organizer_id,
    can_register:
      activity.status === 1 &&
      !myRegistration &&
      registrations.length < capacity &&
      viewer?.role_code !== ROLE.ADMIN,
    my_registration: myRegistration || null,
  }
}

function membershipView(db, membership) {
  const club = findClub(db, membership.club_id)
  const leader = db.users.find((item) => item.student_id === club.leader_id)
  return {
    ...membership,
    club_name: club.club_name,
    category: club.category,
    intro: club.intro,
    club_status: club.status,
    leader_name: leader?.student_name || '待确定',
    founded_date: club.founded_date,
  }
}

function memberView(db, membership) {
  const user = db.users.find((item) => item.student_id === membership.student_id)
  return {
    ...membership,
    student_name: user?.student_name || '未知学生',
    college_name: user?.college_name || '—',
    phone: user?.phone || '—',
  }
}

function auditView(db, audit) {
  const submitter = db.users.find(
    (item) => item.student_id === audit.submitter_id,
  )
  const auditor = db.users.find((item) => item.student_id === audit.auditor_id)
  let title = '业务记录'
  let subtitle = ''
  let detail = {}

  if ([1, 2, 6].includes(audit.biz_type)) {
    const club = db.clubs.find(
      (item) => Number(item.club_id) === Number(audit.biz_id),
    )
    if (club) {
      title = club.club_name
      subtitle = club.category
      detail = decorateClub(db, club, null)
    } else {
      const metadata = parseApplicationOpinion(audit.audit_opinion)
      title = metadata.club_name || '已清理的社团申请'
      subtitle = metadata.category || '社团申请'
      detail = {
        club_id: audit.biz_id,
        club_name: title,
        category: subtitle,
      }
    }
  } else if ([4, 5].includes(audit.biz_type)) {
    const type =
      audit.biz_type === 4 ? ACTIVITY_TYPE.SPORTS : ACTIVITY_TYPE.VOLUNTEER
    const activity = db.activities.find(
      (item) =>
        item.activity_type === type &&
        Number(item.activity_id) === Number(audit.biz_id),
    )
    title = activity?.title || '活动申请'
    subtitle = activity?.location || '活动信息'
    detail = activity ? decorateActivity(db, activity, null) : {}
  } else if (audit.biz_type === 3) {
    const assessment = db.assessments.find(
      (item) => Number(item.assess_id) === Number(audit.biz_id),
    )
    const club = assessment
      ? db.clubs.find((item) => item.club_id === assessment.club_id)
      : null
    title = club?.club_name || '社团考核'
    subtitle = assessment?.academic_year || '学期考核'
    detail = assessment || {}
  }

  return {
    ...audit,
    audit_opinion:
      parseApplicationOpinion(audit.audit_opinion).review_opinion
      || audit.audit_opinion,
    title,
    subtitle,
    detail,
    submitter_name: submitter?.student_name || '未知',
    submitter_college: submitter?.college_name || '—',
    auditor_name: auditor?.student_name || '—',
    applicant: submitter
      ? {
          student_id: submitter.student_id,
          student_name: submitter.student_name,
          college_name: submitter.college_name,
          phone: submitter.phone,
          hobby_tags: db.user_hobby_tags
            .filter((item) => item.student_id === submitter.student_id)
            .sort((a, b) => Number(a.sort_no) - Number(b.sort_no))
            .map((item) => item.tag_code),
        }
      : null,
  }
}

const ASSESSMENT_WEIGHTS = {
  activity_quantity: 15,
  member_scale: 10,
  attendance: 15,
  activity_reputation: 20,
  member_participation: 20,
  admin_review: 20,
}

function assessmentMetrics(db, clubId) {
  const activities = db.activities.filter(
    (item) =>
      Number(item.club_id) === Number(clubId) &&
      [1, 3].includes(item.status),
  )
  const ended = activities.filter((item) => item.status === 3)
  const endedIds = new Set(ended.map((item) => Number(item.activity_id)))
  const members = db.club_members.filter(
    (item) =>
      Number(item.club_id) === Number(clubId) && item.join_status === 1,
  )
  const registrations = db.registrations.filter(
    (item) =>
      item.activity_type === ACTIVITY_TYPE.SPORTS &&
      endedIds.has(Number(item.activity_id)) &&
      item.reg_status !== 2,
  )
  const signed = registrations.filter((item) => item.reg_status === 1)
  const participatingMembers = new Set(
    signed
      .filter((item) => members.some((member) => member.student_id === item.student_id))
      .map((item) => item.student_id),
  )
  const ratings = db.sports_activity_ratings.filter((item) =>
    endedIds.has(Number(item.activity_id)),
  )
  return {
    activity_num: activities.length,
    member_num: members.length,
    participating_member_count: participatingMembers.size,
    attend_rate: registrations.length
      ? (signed.length / registrations.length) * 100
      : 0,
    participation_rate: members.length
      ? (participatingMembers.size / members.length) * 100
      : 0,
    activity_rating: ratings.length
      ? Number(
          (
            ratings.reduce((sum, item) => sum + Number(item.score), 0) /
            ratings.length
          ).toFixed(2),
        )
      : null,
    rating_count: ratings.length,
  }
}

function assessmentComponents(metrics, adminScore) {
  const clamp = (value) => Math.max(0, Math.min(100, value))
  return {
    activity_quantity: clamp((metrics.activity_num / 2) * 100),
    member_scale: clamp((metrics.member_num / 20) * 100),
    attendance: clamp(metrics.attend_rate),
    activity_reputation:
      metrics.rating_count > 0
        ? clamp((metrics.activity_rating / 5) * 100)
        : 70,
    member_participation: clamp(metrics.participation_rate),
    admin_review: adminScore > 0 ? clamp((adminScore / 5) * 100) : 0,
  }
}

function weightedAssessmentScore(components) {
  return Number(
    Object.entries(ASSESSMENT_WEIGHTS)
      .reduce(
        (sum, [key, weight]) => sum + components[key] * weight / 100,
        0,
      )
      .toFixed(1),
  )
}

function assessmentView(db, assessment) {
  const reviewer = db.users.find(
    (item) => item.student_id === assessment.reviewer_id,
  )
  const liveMetrics = assessmentMetrics(db, assessment.club_id)
  const metrics =
    assessment.assess_status === 0
      ? liveMetrics
      : {
          activity_num: assessment.activity_num,
          member_num: assessment.member_num,
          participating_member_count:
            assessment.participating_member_count || 0,
          attend_rate: assessment.attend_rate,
          participation_rate: assessment.participation_rate || 0,
          activity_rating: assessment.activity_rating,
          rating_count: assessment.rating_count || 0,
        }
  const components = assessmentComponents(
    metrics,
    Number(assessment.admin_score || 0),
  )
  const audit = db.audit_records
    .filter(
      (item) =>
        item.biz_type === 3 &&
        Number(item.biz_id) === Number(assessment.assess_id),
    )
    .sort((a, b) => b.audit_id - a.audit_id)[0]
  return {
    ...assessment,
    ...metrics,
    hour_sum: 0,
    component_scores: components,
    formula_weights: ASSESSMENT_WEIGHTS,
    calculated_score:
      assessment.assess_status === 1 &&
      assessment.formula_version !== 'LEGACY'
        ? weightedAssessmentScore(components)
        : null,
    reviewer_name: reviewer?.student_name || null,
    review_opinion: audit?.audit_opinion || null,
  }
}

function parseApplicationOpinion(opinion = '') {
  const match = String(opinion).match(
    /^社团申请：(.*?)；类别：(.*?)；审核意见：(.*)$/s,
  )
  if (!match) return {}
  return {
    club_name: match[1],
    category: match[2],
    review_opinion: match[3],
  }
}

function upsertStudentHourSummary(db, studentId) {
  const approved = db.volunteer_hours.filter(
    (item) => item.student_id === studentId && item.hour_status === 1,
  )
  const signedVolunteer = db.registrations.filter(
    (item) =>
      item.student_id === studentId &&
      item.activity_type === ACTIVITY_TYPE.VOLUNTEER &&
      item.reg_status === 1,
  )
  const summary = {
    student_id: studentId,
    total_hours: Number(
      approved.reduce((sum, item) => sum + Number(item.hours), 0).toFixed(1),
    ),
    hour_count: approved.length,
    volunteer_times: signedVolunteer.length,
  }
  const index = db.volunteer_hour_summary.findIndex(
    (item) => item.student_id === studentId,
  )
  if (index >= 0) db.volunteer_hour_summary[index] = summary
  else db.volunteer_hour_summary.push(summary)
}

function dashboardData(db, user) {
  const upcoming = db.activities
    .filter(
      (item) =>
        item.status === 1 && dayjs(item.start_time).isAfter('2026-11-23 00:00'),
    )
    .sort((a, b) => dayjs(a.start_time).valueOf() - dayjs(b.start_time).valueOf())
    .slice(0, 4)
    .map((item) => decorateActivity(db, item, user))

  const myRegistrations = db.registrations
    .filter(
      (item) =>
        item.student_id === user.student_id &&
        item.reg_status !== 2 &&
        findActivity(db, item.activity_type, item.activity_id).status === 1,
    )
    .map((registration) => {
      const activity = findActivity(
        db,
        registration.activity_type,
        registration.activity_id,
      )
      return {
        ...decorateActivity(db, activity, user),
        registration: registration,
      }
    })

  const myOrganized = db.activities.filter(
    (item) => item.organizer_id === user.student_id && item.status !== 3,
  )
  const myClubMemberships = db.club_members.filter(
    (item) => item.student_id === user.student_id && item.join_status === 1,
  )
  const pendingAudits = db.audit_records.filter(
    (item) => item.audit_result === 0,
  )
  const pendingAssessments = db.assessments.filter(
    (item) => item.assess_status === 0,
  )
  const pendingWorkAudits = pendingAudits.filter(
    (item) => item.biz_type !== 3,
  )
  const activeClubs = db.clubs.filter((item) => item.status === 'active')
  const hour = db.volunteer_hour_summary.find(
    (item) => item.student_id === user.student_id,
  )
  const activityGuide = [
    { month: '6月', value: 12 },
    { month: '7月', value: 8 },
    { month: '8月', value: 16 },
    { month: '9月', value: 22 },
    { month: '10月', value: 18 },
    { month: '11月', value: 28 },
  ]
  const ratingSign = db.activity_signs.find((attendance) => {
    if (attendance.student_id !== user.student_id) {
      return false
    }
    const activity = db.activities.find(
      (item) =>
        item.activity_type === ACTIVITY_TYPE.SPORTS
        && Number(item.activity_id) === Number(attendance.activity_id),
    )
    return (
      activity?.status === 3
      && !activityRating(db, activity.activity_id, user.student_id)
    )
  })
  const ratingActivity = ratingSign
    ? findActivity(
        db,
        ACTIVITY_TYPE.SPORTS,
        ratingSign.activity_id,
      )
    : null
  const ratingTodo = ratingActivity
    ? {
        title: '为已结束活动评分',
        description: `${ratingActivity.title} 已结束，请用五分制分享你的体验。`,
        tone: 'blue',
        action: '去评分',
        route: `/personal/records?rate=${ratingActivity.activity_id}`,
      }
    : null

  if (user.role_code === ROLE.STUDENT && !hasClubResponsibility(db, user)) {
    return {
      stats: [
        {
          label: '已加入社团',
          value: myClubMemberships.length,
          suffix: '个',
          icon: 'club',
          hint: '当前在册',
        },
        {
          label: '进行中报名',
          value: myRegistrations.filter(
            (item) => item.registration.reg_status === 0,
          ).length,
          suffix: '项',
          icon: 'calendar',
          hint: '记得按时参加',
        },
        {
          label: '累计志愿工时',
          value: hour?.total_hours || 0,
          suffix: 'h',
          icon: 'clock',
          hint: `${hour?.hour_count || 0} 条已核定记录`,
        },
        {
          label: '待查看审核',
          value: db.audit_records.filter(
            (item) =>
              item.submitter_id === user.student_id && item.audit_result === 0,
          ).length,
          suffix: '项',
          icon: 'audit',
          hint: '进度实时同步',
        },
      ],
      todos: [
        ...(ratingTodo ? [ratingTodo] : []),
        {
          title: '提交志愿活动总结',
          description: '校园反诈宣传志愿岗通过后，由你负责签到与总结。',
          tone: 'green',
          action: '查看志愿活动',
          route: '/activities/volunteer',
        },
        {
          title: '确认飞盘友谊赛行程',
          description: '11 月 26 日 14:00，东区运动场，请提前十分钟到场。',
          tone: 'orange',
          action: '查看报名',
          route: '/activities/plaza',
        },
      ],
      upcoming,
      myRegistrations,
      activityGuide,
    }
  }

  if (hasClubResponsibility(db, user)) {
    const myClubs = managedClubs(db, user.student_id)
    const myAudits = db.audit_records.filter(
      (item) =>
        item.submitter_id === user.student_id && item.audit_result === 0,
    )
    return {
      stats: [
        {
          label: '管理的社团',
          value: myClubs.length,
          suffix: '个',
          icon: 'club',
          hint: myClubs[0]?.club_name || '暂无社团',
        },
        {
          label: '我发起的活动',
          value: myOrganized.length,
          suffix: '场',
          icon: 'calendar',
          hint: '含审核与已发布活动',
        },
        {
          label: '社团成员',
          value: myClubs[0]?.members_count || 0,
          suffix: '人',
          icon: 'members',
          hint: '已加入成员',
        },
        {
          label: '审核处理中',
          value: myAudits.length,
          suffix: '项',
          icon: 'audit',
          hint: '请留意审核意见',
        },
      ],
      todos: [
        ...(ratingTodo ? [ratingTodo] : []),
        {
          title: '确认社区图书整理签到名单',
          description: '活动将在 11 月 28 日进行，当前已有 2 人报名。',
          tone: 'green',
          action: '管理签到',
          route: '/activities/signin',
        },
        {
          title: '整理已结束活动记录',
          description: '已结束活动统一在活动记录中查看。',
          tone: 'orange',
          action: '查看记录',
          route: '/personal/records',
        },
        {
          title: '维护社团基础资料',
          description: '星河志愿服务社可随时更新简介，变更将进入团委审核。',
          tone: 'blue',
          action: '维护资料',
          route: '/club/manage',
        },
      ],
      upcoming,
      myRegistrations,
      activityGuide,
    }
  }

  return {
    stats: [
      {
        label: '待审核事项',
        value: pendingAudits.length,
        suffix: '项',
        icon: 'audit',
        hint: '社团与活动申请',
      },
      {
        label: '在册社团',
        value: activeClubs.length,
        suffix: '个',
        icon: 'club',
        hint: '覆盖 5 类社团',
      },
      {
        label: '待审定考核',
        value: pendingAssessments.length,
        suffix: '项',
        icon: 'chart',
        hint: '2025-2026 学年',
      },
      {
        label: '近 6 月活动',
        value: 104,
        suffix: '场',
        icon: 'calendar',
        hint: '较上学期增长 16%',
      },
    ],
    todos: pendingWorkAudits.slice(0, 3).map((item, index) => {
      const audit = auditView(db, item)
      return {
        title: `${audit.title} · ${audit.biz_type === 4 || audit.biz_type === 5 ? '活动审核' : '社团审核'}`,
        description: `${audit.submitter_name} 于 ${dayjs(audit.submit_time).format('MM月DD日 HH:mm')} 提交`,
        tone: ['orange', 'green', 'blue'][index],
        action: '立即审核',
        route:
          item.biz_type === 4 || item.biz_type === 5
            ? '/admin/audits/activities'
            : '/admin/audits/clubs',
      }
    }),
    upcoming,
    myRegistrations,
    activityGuide,
  }
}

async function routeRequest(method, path, query, body, db) {
  const parts = path.split('/').filter(Boolean)
  const user = currentUser(db)

  if (method === 'GET' && path === '/auth/me') {
    return publicUser(db, user)
  }

  if (method === 'GET' && path === '/dashboard') {
    return dashboardData(db, user)
  }

  if (method === 'GET' && path === '/notifications') {
    return clone(db.notifications)
  }

  if (path === '/hobbies') {
    requireRole(user, [ROLE.STUDENT])
    if (method === 'GET') {
      return clone({
        tags: publicUser(db, user).hobby_tags,
        options: HOBBY_TAGS.map(({ code, label, description }) => ({
          code,
          label,
          description,
        })),
        max_selections: MAX_HOBBY_TAGS,
      })
    }
    if (method === 'PUT') {
      const values = Array.isArray(body?.tags) ? body.tags : []
      const tags = [...new Set(values.map((item) => String(item).trim()))]
        .filter(Boolean)
      if (!tags.length) throw new Error('请至少选择 1 个兴趣标签')
      if (tags.length > MAX_HOBBY_TAGS) {
        throw new Error(`最多选择 ${MAX_HOBBY_TAGS} 个兴趣标签`)
      }
      const allowed = new Set(HOBBY_TAGS.map((item) => item.code))
      if (tags.some((tag) => !allowed.has(tag))) {
        throw new Error('存在无效的兴趣标签')
      }
      db.user_hobby_tags = db.user_hobby_tags.filter(
        (item) => item.student_id !== user.student_id,
      )
      db.user_hobby_tags.push(
        ...tags.map((tag, index) => ({
          student_id: user.student_id,
          tag_code: tag,
          sort_no: index + 1,
        })),
      )
      saveDb(db)
      return {
        tags,
        max_selections: MAX_HOBBY_TAGS,
      }
    }
  }

  if (method === 'GET' && path === '/clubs') {
    const keyword = (query.get('keyword') || '').trim().toLowerCase()
    const category = query.get('category') || ''
    const requestedStatus = query.get('status')
    const rows = db.clubs
      .filter((club) => {
        if (club.status === 'cancelled') {
          return false
        }
        if (
          requestedStatus &&
          String(club.status) !== String(requestedStatus)
        ) {
          return false
        }
        if (!requestedStatus && user.role_code !== ROLE.ADMIN) {
          if (club.status === 'pending' && club.leader_id !== user.student_id) {
            return false
          }
        }
        if (category && club.category !== category) return false
        if (
          keyword &&
          !`${club.club_name}${club.intro}${club.category}`
            .toLowerCase()
            .includes(keyword)
        ) {
          return false
        }
        return true
      })
      .map((club) => decorateClub(db, club, user))
    return clone(rows)
  }

  if (parts[0] === 'clubs' && parts.length === 2 && method === 'GET') {
    return clone(
      decorateClub(db, findClub(db, parts[1]), user),
    )
  }

  if (
    parts[0] === 'clubs' &&
    parts[2] === 'assessments' &&
    method === 'GET'
  ) {
    const club = findClub(db, parts[1])
    if (
      user.role_code !== ROLE.ADMIN &&
      club.leader_id !== user.student_id
    ) {
      throw new Error('仅该社团负责学生可查看考核记录')
    }
    return clone(
      db.assessments
        .filter((item) => Number(item.club_id) === Number(club.club_id))
        .sort((a, b) => b.academic_year.localeCompare(a.academic_year))
        .map((item) => assessmentView(db, item)),
    )
  }

  if (
    parts[0] === 'clubs' &&
    parts[2] === 'completed-activities' &&
    method === 'GET'
  ) {
    const club = findClub(db, parts[1])
    if (
      user.role_code !== ROLE.ADMIN &&
      club.leader_id !== user.student_id
    ) {
      throw new Error('仅该社团负责学生可查看已完成活动')
    }
    return clone(
      db.activities
        .filter(
          (item) =>
            item.activity_type === ACTIVITY_TYPE.SPORTS &&
            Number(item.club_id) === Number(club.club_id) &&
            item.status === 3,
        )
        .sort(
          (a, b) =>
            dayjs(b.end_time).valueOf() - dayjs(a.end_time).valueOf(),
        )
        .map((activity) => {
          const registrations = registrationsFor(db, activity)
          const signed = registrations.filter(
            (item) => item.reg_status === 1,
          )
          const ratings = db.sports_activity_ratings.filter(
            (item) =>
              Number(item.activity_id) === Number(activity.activity_id),
          )
          return {
            ...activity,
            registered_count: registrations.length,
            signed_count: signed.length,
            attendance_rate: registrations.length
              ? (signed.length / registrations.length) * 100
              : 0,
            rating_count: ratings.length,
            rating_average: ratings.length
              ? Number(
                  (
                    ratings.reduce(
                      (sum, item) => sum + Number(item.score),
                      0,
                    ) / ratings.length
                  ).toFixed(1),
                )
              : null,
          }
        }),
    )
  }

  if (method === 'POST' && path === '/clubs/register') {
    requireRole(user, [ROLE.STUDENT])
    if (
      body.founded_date &&
      dayjs(body.founded_date).isBefore(dayjs().startOf('day'))
    ) {
      throw new Error('拟批准日期不能早于今天')
    }
    if (
      db.clubs.some(
        (item) =>
          item.club_name.trim() === String(body.club_name || '').trim() &&
          item.status !== 'cancelled',
      )
    ) {
      throw new Error('全校已有同名社团，请更换名称')
    }
    const club = {
      club_id: nextId(db.clubs, 'club_id'),
      club_name: body.club_name,
      category: body.category,
      intro: body.intro,
      leader_id: user.student_id,
      founded_date: body.founded_date,
      status: 'pending',
      members_count: 1,
    }
    db.clubs.push(club)
    db.club_members.push({
      member_id: nextId(db.club_members, 'member_id'),
      club_id: club.club_id,
      student_id: user.student_id,
      club_role: 2,
      join_status: 0,
    })
    db.audit_records.push({
      audit_id: nextId(db.audit_records, 'audit_id'),
      biz_type: 1,
      biz_id: club.club_id,
      submitter_id: user.student_id,
      auditor_id: null,
      audit_result: 0,
      audit_opinion: '',
      submit_time: dayjs().format('YYYY-MM-DDTHH:mm:ss'),
      audit_time: null,
    })
    saveDb(db)
    return clone(club)
  }

  if (
    parts[0] === 'clubs' &&
    parts[2] === 'cancel' &&
    method === 'POST'
  ) {
    const club = findClub(db, parts[1])
    if (club.leader_id !== user.student_id) throw new Error('仅社团负责人可申请注销')
    const pending = db.audit_records.some(
      (item) =>
        item.biz_type === 2 &&
        Number(item.biz_id) === club.club_id &&
        item.audit_result === 0,
    )
    if (pending) throw new Error('该社团已有待审核的注销申请')
    club.status = 'cancelling'
    db.audit_records.push({
      audit_id: nextId(db.audit_records, 'audit_id'),
      biz_type: 2,
      biz_id: club.club_id,
      submitter_id: user.student_id,
      auditor_id: null,
      audit_result: 0,
      audit_opinion: body.reason || '',
      submit_time: dayjs().format('YYYY-MM-DDTHH:mm:ss'),
      audit_time: null,
    })
    saveDb(db)
    return clone(club)
  }

  if (parts[0] === 'clubs' && parts.length === 2 && method === 'PUT') {
    const club = findClub(db, parts[1])
    if (club.leader_id !== user.student_id) throw new Error('仅社团负责人可修改资料')
    if (club.status !== 'active') throw new Error('当前社团状态不允许修改资料')
    if (
      db.pending_club_changes.some(
        (item) => item.club_id === club.club_id && item.audit_result === 0,
      )
    ) {
      throw new Error('已有一项资料变更正在审核中')
    }
    const nextName = String(body.club_name || '').trim()
    if (
      db.clubs.some(
        (item) =>
          item.club_id !== club.club_id &&
          item.club_name === nextName &&
          item.status !== 'cancelled',
      )
    ) {
      throw new Error('全校已有同名社团')
    }
    const requested = {
      club_name: nextName,
      category: body.category,
      intro: body.intro,
      founded_date: body.founded_date,
    }
    const change = {
      change_id: nextId(db.pending_club_changes, 'change_id'),
      club_id: club.club_id,
      requested,
      submitter_id: user.student_id,
      submit_time: dayjs().format('YYYY-MM-DDTHH:mm:ss'),
      audit_result: 0,
    }
    db.pending_club_changes.push(change)
    db.audit_records.push({
      audit_id: nextId(db.audit_records, 'audit_id'),
      biz_type: 6,
      biz_id: club.club_id,
      submitter_id: user.student_id,
      auditor_id: null,
      audit_result: 0,
      audit_opinion: '',
      submit_time: change.submit_time,
      audit_time: null,
    })
    saveDb(db)
    return clone(change)
  }

  if (
    parts[0] === 'clubs' &&
    parts[2] === 'members' &&
    method === 'GET'
  ) {
    const club = findClub(db, parts[1])
    if (
      club.leader_id !== user.student_id &&
      user.role_code !== ROLE.ADMIN
    ) {
      throw new Error('无权查看该社团成员')
    }
    const statusQuery = query.get('join_status')
    const rows = db.club_members
      .filter(
        (item) =>
          Number(item.club_id) === club.club_id &&
          (statusQuery === null ||
            item.join_status === Number(statusQuery)),
      )
      .map((item) => memberView(db, item))
    return clone(rows)
  }

  if (
    parts[0] === 'clubs' &&
    parts[2] === 'members' &&
    parts[3] &&
    method === 'PUT'
  ) {
    const club = findClub(db, parts[1])
    if (club.leader_id !== user.student_id) throw new Error('仅负责人可处理成员申请')
    const membership = db.club_members.find(
      (item) => Number(item.member_id) === Number(parts[3]),
    )
    if (!membership || membership.club_id !== club.club_id) {
      throw new Error('成员申请不存在')
    }
    membership.join_status = Number(body.join_status)
    membership.review_time = dayjs().format('YYYY-MM-DDTHH:mm:ss')
    membership.review_opinion = String(body.review_opinion || '').trim()
    if (membership.join_status === 1) {
      club.members_count = clubMembers(db, club.club_id, 1).length
    }
    saveDb(db)
    return clone(memberView(db, membership))
  }

  if (
    parts[0] === 'clubs' &&
    parts[2] === 'join' &&
    method === 'POST'
  ) {
    requireRole(user, [ROLE.STUDENT])
    const club = findClub(db, parts[1])
    if (club.status !== 'active') throw new Error('该社团当前不可申请加入')
    const existing = db.club_members.find(
      (item) =>
        item.club_id === club.club_id && item.student_id === user.student_id,
    )
    if (existing && existing.join_status === 1) throw new Error('你已加入该社团')
    if (existing && existing.join_status === 0) throw new Error('你的入社申请正在处理中')
    const application = {
      application_reason: String(body.application_reason || '').trim(),
      applicant_hobbies: String(body.applicant_hobbies || '').trim(),
      relevant_experience: String(body.relevant_experience || '').trim(),
      apply_time: dayjs().format('YYYY-MM-DDTHH:mm:ss'),
      review_time: null,
      review_opinion: null,
    }
    if (!application.application_reason) throw new Error('请填写加入社团的理由')
    if (!application.applicant_hobbies) throw new Error('请填写你的兴趣爱好')
    if (existing) {
      Object.assign(existing, { join_status: 0, ...application })
    } else {
      db.club_members.push({
        member_id: nextId(db.club_members, 'member_id'),
        club_id: club.club_id,
        student_id: user.student_id,
        club_role: 1,
        join_status: 0,
        ...application,
      })
    }
    saveDb(db)
    return { success: true }
  }

  if (
    parts[0] === 'clubs' &&
    parts[2] === 'exit' &&
    method === 'POST'
  ) {
    const club = findClub(db, parts[1])
    if (club.leader_id === user.student_id) throw new Error('负责人请先完成社团移交')
    const membership = db.club_members.find(
      (item) =>
        item.club_id === club.club_id && item.student_id === user.student_id,
    )
    if (!membership || !([0, 1].includes(membership.join_status))) {
      throw new Error('没有可退出的社团关系')
    }
    membership.join_status = 2
    club.members_count = clubMembers(db, club.club_id, 1).length
    saveDb(db)
    return { success: true }
  }

  if (method === 'GET' && path === '/memberships/mine') {
    return clone(
      db.club_members
        .filter((item) => item.student_id === user.student_id)
        .map((item) => membershipView(db, item)),
    )
  }

  if (method === 'GET' && path === '/club-applications/mine') {
    return clone(
      db.audit_records
        .filter(
          (item) =>
            item.biz_type === 1 &&
            item.submitter_id === user.student_id &&
            !String(item.audit_opinion || '').startsWith('[社团资料变更]'),
        )
        .sort((a, b) => dayjs(b.submit_time).valueOf() - dayjs(a.submit_time).valueOf())
        .map((audit) => {
          const club = db.clubs.find(
            (item) => Number(item.club_id) === Number(audit.biz_id),
          )
          const metadata = parseApplicationOpinion(audit.audit_opinion)
          return {
            audit_id: audit.audit_id,
            club_id: audit.biz_id,
            club_name: club?.club_name || metadata.club_name || '已清理的社团申请',
            category: club?.category || metadata.category || '社团申请',
            founded_date: club?.founded_date || null,
            status:
              audit.audit_result === 0
                ? 'pending'
                : audit.audit_result === 1
                  ? club?.status || 'active'
                  : 'rejected',
            audit_result: audit.audit_result,
            review_opinion:
              metadata.review_opinion || audit.audit_opinion || '',
            submit_time: audit.submit_time,
            audit_time: audit.audit_time,
            leader_id: user.student_id,
            leader_name: user.student_name,
            college_name: user.college_name,
            member_count: club?.members_count || 0,
            is_manager: true,
          }
        }),
    )
  }

  if (path === '/activity-plaza/posts') {
    if (method === 'GET') {
      return clone(
        [...db.activity_plaza_posts]
          .sort((a, b) =>
            b.create_time.localeCompare(a.create_time)
            || Number(b.post_id) - Number(a.post_id),
          )
          .slice(0, 100)
          .map((post) => activityPlazaPostView(db, post, user)),
      )
    }
    if (method === 'POST') {
      requireRole(user, [ROLE.STUDENT])
      const title = String(body.title || '').trim()
      const content = String(body.content || '').trim()
      const images = Array.isArray(body.images) ? body.images : []
      if (!title) throw new Error('请填写讨论标题')
      if (title.length > 120) throw new Error('讨论标题不能超过 120 个字符')
      if (content.length > 1000) throw new Error('讨论正文不能超过 1000 个字符')
      if (!content && !images.length) {
        throw new Error('请填写讨论内容或上传至少一张图片')
      }
      if (images.length > 3) throw new Error('每篇帖子最多上传 3 张图片')
      const post = {
        post_id: nextId(db.activity_plaza_posts, 'post_id'),
        student_id: user.student_id,
        title,
        content,
        create_time: dayjs().format('YYYY-MM-DDTHH:mm:ss'),
        images: images.map((image, index) => {
          const contentType = String(image.content_type || '').toLowerCase()
          if (
            !['image/jpeg', 'image/png', 'image/gif', 'image/webp'].includes(
              contentType,
            )
          ) {
            throw new Error('仅支持 JPG、PNG、GIF 或 WebP 图片')
          }
          const encoded = String(image.data_base64 || '')
          if (!encoded) throw new Error('图片数据格式不正确')
          return {
            image_id:
              Math.max(
                0,
                ...db.activity_plaza_posts.flatMap((item) =>
                  (item.images || []).map((picture) => Number(picture.image_id)),
                ),
              ) + index + 1,
            file_name: image.file_name || 'image',
            content_type: contentType,
            file_size: Math.ceil((encoded.length * 3) / 4),
            image_url: `data:${contentType};base64,${encoded}`,
          }
        }),
      }
      db.activity_plaza_posts.push(post)
      saveDb(db)
      return clone(activityPlazaPostView(db, post, user))
    }
  }

  if (
    method === 'POST'
    && parts[0] === 'activity-plaza'
    && parts[1] === 'posts'
    && parts[3] === 'likes'
  ) {
    requireRole(user, [ROLE.STUDENT])
    const post = db.activity_plaza_posts.find(
      (item) => Number(item.post_id) === Number(parts[2]),
    )
    if (!post) throw new Error('帖子不存在或已删除')
    if (post.student_id === user.student_id) throw new Error('不能给自己的帖子点赞')
    const index = db.activity_plaza_post_likes.findIndex(
      (item) =>
        Number(item.post_id) === Number(post.post_id)
        && item.student_id === user.student_id,
    )
    const liked = index < 0
    if (liked) {
      db.activity_plaza_post_likes.push({
        post_id: post.post_id,
        student_id: user.student_id,
        create_time: dayjs().format('YYYY-MM-DDTHH:mm:ss'),
      })
    } else {
      db.activity_plaza_post_likes.splice(index, 1)
    }
    saveDb(db)
    return {
      post_id: post.post_id,
      liked,
      like_count: db.activity_plaza_post_likes.filter(
        (item) => Number(item.post_id) === Number(post.post_id),
      ).length,
    }
  }

  if (
    method === 'POST'
    && parts[0] === 'activity-plaza'
    && parts[1] === 'posts'
    && parts[3] === 'replies'
  ) {
    requireRole(user, [ROLE.STUDENT])
    const post = db.activity_plaza_posts.find(
      (item) => Number(item.post_id) === Number(parts[2]),
    )
    if (!post) throw new Error('帖子不存在或已删除')
    const content = String(body.content || '').trim()
    if (!content) throw new Error('请填写回复内容')
    if (content.length > 500) throw new Error('回复不能超过 500 个字符')
    const reply = {
      reply_id: nextId(db.activity_plaza_replies, 'reply_id'),
      post_id: post.post_id,
      student_id: user.student_id,
      content,
      create_time: dayjs().format('YYYY-MM-DDTHH:mm:ss'),
    }
    db.activity_plaza_replies.push(reply)
    saveDb(db)
    return clone(
      activityPlazaPostView(db, post, user).replies.find(
        (item) => Number(item.reply_id) === Number(reply.reply_id),
      ),
    )
  }

  if (
    method === 'DELETE'
    && parts[0] === 'activity-plaza'
    && parts[1] === 'posts'
    && parts.length === 3
  ) {
    requireRole(user, [ROLE.ADMIN])
    const postIndex = db.activity_plaza_posts.findIndex(
      (item) => Number(item.post_id) === Number(parts[2]),
    )
    if (postIndex < 0) throw new Error('帖子不存在或已删除')
    const postId = Number(parts[2])
    db.activity_plaza_posts.splice(postIndex, 1)
    db.activity_plaza_replies = db.activity_plaza_replies.filter(
      (item) => Number(item.post_id) !== postId,
    )
    db.activity_plaza_post_likes = db.activity_plaza_post_likes.filter(
      (item) => Number(item.post_id) !== postId,
    )
    saveDb(db)
    return { success: true }
  }

  if (
    method === 'DELETE'
    && parts[0] === 'activity-plaza'
    && parts[1] === 'posts'
    && parts[3] === 'replies'
  ) {
    requireRole(user, [ROLE.ADMIN])
    const replyIndex = db.activity_plaza_replies.findIndex(
      (item) =>
        Number(item.post_id) === Number(parts[2])
        && Number(item.reply_id) === Number(parts[4]),
    )
    if (replyIndex < 0) throw new Error('回复不存在或已删除')
    db.activity_plaza_replies.splice(replyIndex, 1)
    saveDb(db)
    return { success: true }
  }

  if (method === 'GET' && path === '/activities') {
    const type = query.get('activity_type')
    const status = query.get('status')
    const keyword = (query.get('keyword') || '').trim().toLowerCase()
    const mine = query.get('mine') === '1'
    const rows = db.activities
      .filter((activity) => {
        if (activity.status === 3) return false
        if (type && activity.activity_type !== type) return false
        if (status !== null && activity.status !== Number(status)) return false
        if (mine && activity.organizer_id !== user.student_id) return false
        if (
          keyword &&
          !`${activity.title}${activity.location}`
            .toLowerCase()
            .includes(keyword)
        ) {
          return false
        }
        if (user.role_code === ROLE.ADMIN) return true
        if (mine) return activity.organizer_id === user.student_id
        if (activity.status === 1) return true
        if (activity.organizer_id === user.student_id) return true
        return db.registrations.some(
          (registration) =>
            registration.activity_type === activity.activity_type &&
            Number(registration.activity_id) === activity.activity_id &&
            registration.student_id === user.student_id,
        )
      })
      .sort((a, b) => dayjs(b.create_time).valueOf() - dayjs(a.create_time).valueOf())
      .map((item) => decorateActivity(db, item, user))
    return clone(rows)
  }

  if (method === 'POST' && path === '/activities') {
    requireRole(user, [ROLE.STUDENT])
    const type = body.activity_type
    if (![ACTIVITY_TYPE.SPORTS, ACTIVITY_TYPE.VOLUNTEER].includes(type)) {
      throw new Error('活动类型不正确')
    }
    if (type === ACTIVITY_TYPE.SPORTS && !hasClubResponsibility(db, user)) {
      throw new Error('文体活动仅限负责社团的学生提交')
    }
    if (
      dayjs(body.start_time).isBefore(dayjs().startOf('day'))
      || dayjs(body.end_time).isBefore(dayjs().startOf('day'))
    ) {
      throw new Error('活动日期不能早于今天')
    }
    if (dayjs(body.end_time).isBefore(dayjs(body.start_time))) {
      throw new Error('结束时间不能早于开始时间')
    }
    let clubId = null
    if (type === ACTIVITY_TYPE.SPORTS) {
      const managedClub = db.clubs.find(
        (item) =>
          item.club_id === Number(body.club_id) &&
          item.leader_id === user.student_id &&
          item.status === 'active',
      )
      if (!managedClub) throw new Error('文体活动必须选择一个由你管理的社团')
      clubId = managedClub.club_id
    }
    const activityId =
      type === ACTIVITY_TYPE.SPORTS
        ? nextId(
            db.activities.filter(
              (item) => item.activity_type === ACTIVITY_TYPE.SPORTS,
            ),
            'activity_id',
          ) + 999
        : nextId(
            db.activities.filter(
              (item) => item.activity_type === ACTIVITY_TYPE.VOLUNTEER,
            ),
            'activity_id',
          ) + 1999
    const activity = {
      activity_id: activityId,
      activity_type: type,
      club_id: clubId,
      organizer_id: user.student_id,
      title: String(body.title || '').trim(),
      content: body.content || '',
      start_time: body.start_time,
      end_time: body.end_time,
      location: body.location,
      summary: '',
      status: 0,
      create_time: dayjs().format('YYYY-MM-DDTHH:mm:ss'),
      ...(type === ACTIVITY_TYPE.SPORTS
        ? {
            capacity: Number(body.capacity),
          }
        : {
            volunteer_num: Number(body.volunteer_num),
            volunteer_hours: Number(body.volunteer_hours),
          }),
    }
    db.activities.push(activity)
    db.audit_records.push({
      audit_id: nextId(db.audit_records, 'audit_id'),
      biz_type: type === ACTIVITY_TYPE.SPORTS ? 4 : 5,
      biz_id: activityId,
      submitter_id: user.student_id,
      auditor_id: null,
      audit_result: 0,
      audit_opinion: '',
      submit_time: activity.create_time,
      audit_time: null,
    })
    saveDb(db)
    return clone(decorateActivity(db, activity, user))
  }

  if (method === 'GET' && path === '/registrations/mine') {
    const rows = db.registrations
      .filter((item) => item.student_id === user.student_id)
      .map((registration) => {
        const activity = findActivity(
          db,
          registration.activity_type,
          registration.activity_id,
        )
        return {
          ...registration,
          activity: decorateActivity(db, activity, user),
        }
      })
      .sort(
        (a, b) =>
          dayjs(b.activity.start_time).valueOf() -
          dayjs(a.activity.start_time).valueOf(),
      )
    return clone(rows)
  }

  if (
    parts[0] === 'activities' &&
    parts[3] === 'registrations' &&
    method === 'POST'
  ) {
    requireRole(user, [ROLE.STUDENT])
    const activity = findActivity(db, parts[1], parts[2])
    if (activity.status !== 1) throw new Error('活动当前不可报名')
    const registrations = registrationsFor(db, activity)
    if (
      registrations.some(
        (item) => item.student_id === user.student_id && item.reg_status !== 2,
      )
    ) {
      throw new Error('你已经报名该活动')
    }
    const capacity =
      activity.activity_type === ACTIVITY_TYPE.VOLUNTEER
        ? activity.volunteer_num
        : activity.capacity
    if (registrations.length >= capacity) throw new Error('活动名额已满')
    const existing = db.registrations.find(
      (item) =>
        item.activity_type === activity.activity_type &&
        Number(item.activity_id) === activity.activity_id &&
        item.student_id === user.student_id,
    )
    const payload = {
      activity_type: activity.activity_type,
      activity_id: activity.activity_id,
      student_id: user.student_id,
      reg_status: 0,
      reg_time: dayjs().format('YYYY-MM-DDTHH:mm:ss'),
      participant_role:
        activity.activity_type === ACTIVITY_TYPE.VOLUNTEER ? 2 : 1,
    }
    let registration
    if (existing) {
      Object.assign(existing, payload)
      registration = existing
    } else {
      registration = {
        registration_id: nextId(db.registrations, 'registration_id'),
        ...payload,
      }
      db.registrations.push(registration)
    }
    saveDb(db)
    return clone(registration)
  }

  if (
    parts[0] === 'registrations' &&
    parts[3] === 'cancel' &&
    method === 'POST'
  ) {
    const activity = findActivity(db, parts[1], parts[2])
    if (activity.status !== 1) {
      throw new Error('活动已结束或当前不可取消报名')
    }
    const registration = db.registrations.find(
      (item) =>
        item.student_id === user.student_id &&
        item.activity_type === parts[1] &&
        Number(item.activity_id) === Number(parts[2]) &&
        item.reg_status === 0,
    )
    if (!registration) throw new Error('未找到可取消的报名记录')
    registration.reg_status = 2
    saveDb(db)
    return clone(registration)
  }

  if (
    parts[0] === 'activities' &&
    parts[3] === 'registrations' &&
    method === 'GET'
  ) {
    const activity = findActivity(db, parts[1], parts[2])
    if (
      activity.organizer_id !== user.student_id &&
      user.role_code !== ROLE.ADMIN
    ) {
      throw new Error('仅活动负责人可查看报名名单')
    }
    return clone(
      registrationsFor(db, activity)
        .map((registration) => {
          const student = db.users.find(
            (item) => item.student_id === registration.student_id,
          )
          const sign = db.activity_signs.find(
            (item) =>
              item.activity_type === activity.activity_type &&
              Number(item.activity_id) === activity.activity_id &&
              item.student_id === registration.student_id,
          )
          return {
            ...registration,
            student_name: student?.student_name || '未知学生',
            college_name: student?.college_name || '—',
            phone: student?.phone || '—',
            sign_time: sign?.sign_time || null,
            sign_type: sign?.sign_type || null,
          }
        })
        .sort((a, b) => dayjs(a.reg_time).valueOf() - dayjs(b.reg_time).valueOf()),
    )
  }

  if (
    parts[0] === 'activities' &&
    parts[3] === 'signins' &&
    method === 'POST'
  ) {
    requireRole(user, [ROLE.STUDENT])
    const activity = findActivity(db, parts[1], parts[2])
    if (activity.organizer_id !== user.student_id) throw new Error('仅活动负责人可执行签到')
    if (activity.status !== 1) throw new Error('活动当前不可签到')
    const registration = registrationsFor(db, activity).find(
      (item) => item.student_id === body.student_id,
    )
    if (!registration) throw new Error('该学生未报名此活动')
    if (registration.reg_status === 1) throw new Error('该学生已完成签到')
    registration.reg_status = 1
    const sign = {
      sign_id: nextId(db.activity_signs, 'sign_id'),
      activity_type: activity.activity_type,
      activity_id: activity.activity_id,
      student_id: body.student_id,
      sign_time: dayjs().format('YYYY-MM-DDTHH:mm:ss'),
      sign_type: Number(body.sign_type || 2),
    }
    db.activity_signs.push(sign)
    if (activity.activity_type === ACTIVITY_TYPE.VOLUNTEER) {
      const existingHour = db.volunteer_hours.find(
        (item) =>
          Number(item.activity_id) === activity.activity_id &&
          item.activity_type === ACTIVITY_TYPE.VOLUNTEER &&
          item.student_id === body.student_id,
      )
      if (!existingHour) {
        db.volunteer_hours.push({
          hour_id: nextId(db.volunteer_hours, 'hour_id'),
          activity_type: ACTIVITY_TYPE.VOLUNTEER,
          activity_id: activity.activity_id,
          student_id: body.student_id,
          hours: activity.volunteer_hours,
          hour_status: 0,
          approver_id: null,
          create_time: dayjs().format('YYYY-MM-DDTHH:mm:ss'),
          remark: '签到后自动生成，等待负责人核定。',
        })
      }
      upsertStudentHourSummary(db, body.student_id)
    }
    saveDb(db)
    return clone(sign)
  }

  if (
    parts[0] === 'activities' &&
    parts[3] === 'summary' &&
    method === 'PUT'
  ) {
    const activity = findActivity(db, parts[1], parts[2])
    if (activity.organizer_id !== user.student_id) throw new Error('仅活动负责人可填写总结')
    if (activity.status !== 1) throw new Error('活动当前不可编辑总结')
    activity.summary = String(body.summary || '').trim()
    saveDb(db)
    return clone(decorateActivity(db, activity, user))
  }

  if (
    parts[0] === 'activities' &&
    parts[3] === 'finish' &&
    method === 'POST'
  ) {
    const activity = findActivity(db, parts[1], parts[2])
    if (activity.organizer_id !== user.student_id) throw new Error('仅活动负责人可结束活动')
    if (activity.status !== 1) throw new Error('活动当前不可结束')
    if (!String(body.summary || activity.summary || '').trim()) {
      throw new Error('请先填写活动总结')
    }
    activity.summary = body.summary || activity.summary
    activity.status = 3
    if (activity.activity_type === ACTIVITY_TYPE.VOLUNTEER) {
      const signed = registrationsFor(db, activity).filter(
        (item) => item.reg_status === 1,
      )
      signed.forEach((registration) => {
        const existingHour = db.volunteer_hours.find(
          (item) =>
            Number(item.activity_id) === activity.activity_id &&
            item.activity_type === ACTIVITY_TYPE.VOLUNTEER &&
            item.student_id === registration.student_id,
        )
        if (!existingHour) {
          db.volunteer_hours.push({
            hour_id: nextId(db.volunteer_hours, 'hour_id'),
            activity_type: ACTIVITY_TYPE.VOLUNTEER,
            activity_id: activity.activity_id,
            student_id: registration.student_id,
            hours: activity.volunteer_hours,
            hour_status: 0,
            approver_id: null,
            create_time: dayjs().format('YYYY-MM-DDTHH:mm:ss'),
            remark: '活动结束自动生成，等待核定。',
          })
        }
        upsertStudentHourSummary(db, registration.student_id)
      })
    }
    saveDb(db)
    return clone(decorateActivity(db, activity, user))
  }

  if (
    parts[0] === 'activities' &&
    parts[1] === ACTIVITY_TYPE.VOLUNTEER &&
    parts[3] === 'hours'
  ) {
    const activity = findActivity(db, ACTIVITY_TYPE.VOLUNTEER, parts[2])
    if (activity.organizer_id !== user.student_id) {
      throw new Error('仅活动负责人可核定志愿工时')
    }
    if (activity.status !== 3) throw new Error('活动结束后才能核定志愿工时')
    if (method === 'GET' && parts.length === 4) {
      return clone(
        db.volunteer_hours
          .filter(
            (item) => Number(item.activity_id) === Number(activity.activity_id),
          )
          .map((item) => {
            const student = db.users.find(
              (candidate) => candidate.student_id === item.student_id,
            )
            const approver = db.users.find(
              (candidate) => candidate.student_id === item.approver_id,
            )
            const sign = db.activity_signs.find(
              (candidate) =>
                Number(candidate.activity_id) === activity.activity_id &&
                candidate.student_id === item.student_id,
            )
            return {
              ...item,
              student_name: student?.student_name || '未知学生',
              college_name: student?.college_name || '—',
              approver_name: approver?.student_name || null,
              sign_time: sign?.sign_time || null,
            }
          }),
      )
    }
    if (method === 'PUT' && parts.length === 5) {
      const hour = db.volunteer_hours.find(
        (item) =>
          Number(item.hour_id) === Number(parts[4]) &&
          Number(item.activity_id) === Number(activity.activity_id),
      )
      if (!hour) throw new Error('志愿工时记录不存在')
      const nextStatus = Number(body.hour_status)
      if (![1, 2].includes(nextStatus)) {
        throw new Error('工时核定结果只能是1或2')
      }
      const nextHours =
        body.hours === undefined || body.hours === ''
          ? Number(hour.hours)
          : Number(body.hours)
      if (!Number.isFinite(nextHours) || nextHours < 0) {
        throw new Error('认定工时必须是大于等于0的数字')
      }
      hour.hours = nextHours
      hour.hour_status = nextStatus
      hour.approver_id = user.student_id
      hour.remark =
        String(body.remark || '').trim()
        || (nextStatus === 1 ? '负责人已核定' : '负责人不予认定')
      upsertStudentHourSummary(db, hour.student_id)
      saveDb(db)
      return clone(hour)
    }
  }

  if (
    parts[0] === 'activities' &&
    parts[1] === 'sports' &&
    parts[3] === 'rating'
  ) {
    const activity = findActivity(db, ACTIVITY_TYPE.SPORTS, parts[2])
    if (method === 'GET') {
      return clone(activityRatingView(db, activity, user))
    }
    if (method === 'PUT') {
      requireRole(user, [ROLE.STUDENT])
      const score = Number(body.score)
      if (!Number.isInteger(score) || score < 1 || score > 5) {
        throw new Error('评分必须是 1 至 5 分')
      }
      if (activity.status !== 3) throw new Error('活动结束后才能评分')
      const attended = db.activity_signs.some(
        (item) =>
          Number(item.activity_id) === Number(activity.activity_id)
          && item.student_id === user.student_id,
      )
      if (!attended) {
        throw new Error('只有完成签到的活动参与者可以评分')
      }
      const existing = activityRating(
        db,
        activity.activity_id,
        user.student_id,
      )
      if (existing) {
        existing.score = score
        existing.rate_time = dayjs().format('YYYY-MM-DDTHH:mm:ss')
      } else {
        db.sports_activity_ratings.push({
          activity_id: activity.activity_id,
          student_id: user.student_id,
          score,
          rate_time: dayjs().format('YYYY-MM-DDTHH:mm:ss'),
        })
      }
      saveDb(db)
      return clone(activityRatingView(db, activity, user))
    }
  }

  if (method === 'GET' && path === '/activity-records/mine') {
    const registrationRows = db.registrations
      .filter(
        (item) =>
          item.student_id === user.student_id
          && item.reg_status !== 2,
      )
      .map((registration) => {
        const activity = findActivity(
          db,
          registration.activity_type,
          registration.activity_id,
        )
        const canRate =
          registration.activity_type === ACTIVITY_TYPE.SPORTS
          && activity.status === 3
          && db.activity_signs.some(
            (item) =>
              Number(item.activity_id) === Number(activity.activity_id)
              && item.student_id === user.student_id,
          )
        const myRating = canRate
          ? activityRating(db, activity.activity_id, user.student_id) || null
          : null
        const ratings = db.sports_activity_ratings.filter(
          (item) =>
            Number(item.activity_id) === Number(activity.activity_id),
        )
        return {
          ...registration,
          record_kind: 'registration',
          activity: decorateActivity(db, activity, user),
          can_rate: canRate,
          my_rating: myRating,
          rating_count: ratings.length,
          rating_average: ratings.length
            ? Number(
                (
                  ratings.reduce((sum, item) => sum + Number(item.score), 0)
                  / ratings.length
                ).toFixed(1),
              )
            : null,
        }
      })
    const organizerRows = db.activities
      .filter(
        (item) =>
          item.organizer_id === user.student_id
          && [1, 3].includes(item.status),
      )
      .map((activity) => ({
        activity_type: activity.activity_type,
        activity_id: activity.activity_id,
        student_id: user.student_id,
        reg_status: null,
        participant_role: 3,
        record_kind: 'organized',
        activity: decorateActivity(db, activity, user),
      }))
    const rows = [...registrationRows, ...organizerRows]
      .filter(
        (item, index, all) =>
          all.findIndex(
            (candidate) =>
              candidate.activity_type === item.activity_type &&
              candidate.activity_id === item.activity_id &&
              candidate.record_kind === item.record_kind,
          ) === index,
      )
      .sort(
        (a, b) =>
          dayjs(b.activity.start_time).valueOf() -
          dayjs(a.activity.start_time).valueOf(),
      )
    return clone(rows)
  }

  if (method === 'GET' && path === '/volunteer-hours/mine') {
    const summary = db.volunteer_hour_summary.find(
      (item) => item.student_id === user.student_id,
    ) || {
      student_id: user.student_id,
      total_hours: 0,
      hour_count: 0,
      volunteer_times: 0,
    }
    const records = db.volunteer_hours
      .filter((item) => item.student_id === user.student_id)
      .map((item) => {
        const activity = findActivity(
          db,
          ACTIVITY_TYPE.VOLUNTEER,
          item.activity_id,
        )
        return {
          ...item,
          activity_title: activity.title,
          activity_start_time: activity.start_time,
          location: activity.location,
        }
      })
      .sort(
        (a, b) =>
          dayjs(b.activity_start_time).valueOf() -
          dayjs(a.activity_start_time).valueOf(),
      )
    return clone({ summary, records })
  }

  if (method === 'GET' && path === '/volunteer-hours/ranking') {
    let previousHours = null
    let previousRank = 0
    const rows = db.users
      .filter((item) => item.role_code === ROLE.STUDENT)
      .map((student) => {
        const summary = db.volunteer_hour_summary.find(
          (item) => item.student_id === student.student_id,
        )
        return {
          student_id: student.student_id,
          student_name: student.student_name,
          college_name: student.college_name,
          total_hours: Number(summary?.total_hours || 0),
          hour_count: Number(summary?.hour_count || 0),
          volunteer_times: Number(summary?.volunteer_times || 0),
          like_count: db.volunteer_hour_likes.filter(
            (item) => item.target_student_id === student.student_id,
          ).length,
          liked_by_me: db.volunteer_hour_likes.some(
            (item) =>
              item.liker_student_id === user.student_id
              && item.target_student_id === student.student_id,
          ),
        }
      })
      .sort(
        (a, b) =>
          b.total_hours - a.total_hours ||
          b.volunteer_times - a.volunteer_times ||
          b.hour_count - a.hour_count ||
          a.student_id.localeCompare(b.student_id),
      )
      .map((row, index) => {
        if (row.total_hours !== previousHours) {
          previousRank = index + 1
          previousHours = row.total_hours
        }
        return { ...row, rank_no: previousRank }
      })
    return clone(rows)
  }

  if (
    parts[0] === 'volunteer-hours' &&
    parts[1] === 'ranking' &&
    parts[3] === 'like' &&
    method === 'POST'
  ) {
    requireRole(user, [ROLE.STUDENT])
    const targetId = parts[2]
    if (targetId === user.student_id) {
      throw new Error('不能给自己的志愿排行点赞')
    }
    const target = db.users.find(
      (item) => item.student_id === targetId && item.role_code === ROLE.STUDENT,
    )
    if (!target) throw new Error('学生不存在')
    const index = db.volunteer_hour_likes.findIndex(
      (item) =>
        item.liker_student_id === user.student_id
        && item.target_student_id === targetId,
    )
    const liked = index < 0
    if (liked) {
      db.volunteer_hour_likes.push({
        liker_student_id: user.student_id,
        target_student_id: targetId,
        create_time: dayjs().format('YYYY-MM-DDTHH:mm:ss'),
      })
    } else {
      db.volunteer_hour_likes.splice(index, 1)
    }
    saveDb(db)
    return {
      target_student_id: targetId,
      liked,
      like_count: db.volunteer_hour_likes.filter(
        (item) => item.target_student_id === targetId,
      ).length,
    }
  }

  if (method === 'GET' && path === '/audits') {
    requireRole(user, [ROLE.ADMIN])
    const bizTypes = (query.get('biz_types') || '')
      .split(',')
      .filter(Boolean)
      .map(Number)
    const result = query.get('audit_result')
    const rows = db.audit_records
      .filter((item) => {
        if (bizTypes.length && !bizTypes.includes(item.biz_type)) return false
        if (
          result !== null &&
          item.audit_result !== Number(result)
        ) {
          return false
        }
        if ([4, 5].includes(item.biz_type)) {
          const activity = findActivity(db, item.biz_type === 4 ? ACTIVITY_TYPE.SPORTS : ACTIVITY_TYPE.VOLUNTEER, item.biz_id)
          if (activity.status === 3) return false
        }
        return true
      })
      .map((item) => auditView(db, item))
      .sort((a, b) => {
        if (a.audit_result !== b.audit_result) return a.audit_result - b.audit_result
        return dayjs(b.submit_time).valueOf() - dayjs(a.submit_time).valueOf()
      })
    return clone(rows)
  }

  if (
    parts[0] === 'audits' &&
    parts[2] === 'review' &&
    method === 'POST'
  ) {
    requireRole(user, [ROLE.ADMIN])
    const audit = db.audit_records.find(
      (item) => Number(item.audit_id) === Number(parts[1]),
    )
    if (!audit) throw new Error('审核记录不存在')
    if (audit.audit_result !== 0) throw new Error('该申请已完成审核')
    const result = Number(body.audit_result)
    if (![1, 2].includes(result)) throw new Error('审核结果无效')
    audit.audit_result = result
    audit.audit_opinion = String(body.audit_opinion || '').trim()
    audit.auditor_id = user.student_id
    audit.audit_time = dayjs().format('YYYY-MM-DDTHH:mm:ss')

    if ([1, 2, 6].includes(audit.biz_type)) {
      const club = findClub(db, audit.biz_id)
      if (audit.biz_type === 1) {
        club.status = result === 1 ? 'active' : 'rejected'
        if (result === 1) {
          club.founded_date = dayjs().format('YYYY-MM-DD')
          const membership = db.club_members.find(
            (item) =>
              item.club_id === club.club_id &&
              item.student_id === club.leader_id,
          )
          if (membership) membership.join_status = 1
        } else {
          const leaderId = club.leader_id
          audit.audit_opinion = (
            `社团申请：${club.club_name}；类别：${club.category}；审核意见：`
            + audit.audit_opinion
          ).slice(0, 255)
          db.clubs = db.clubs.filter(
            (item) => Number(item.club_id) !== Number(club.club_id),
          )
          db.club_members = db.club_members.filter(
            (item) => Number(item.club_id) !== Number(club.club_id),
          )
          saveDb(db)
          return clone({ audit_id: audit.audit_id, audit_result: result })
        }
      } else if (audit.biz_type === 2) {
        club.status = result === 1 ? 'cancelled' : 'active'
        if (result === 1) {
          db.club_members
            .filter((item) => Number(item.club_id) === Number(club.club_id))
            .forEach((item) => {
              if ([0, 1].includes(item.join_status)) item.join_status = 2
            })
        }
      } else if (audit.biz_type === 6) {
        const change = db.pending_club_changes.find(
          (item) =>
            item.club_id === club.club_id && item.audit_result === 0,
        )
        if (change) {
          change.audit_result = result
          if (result === 1) Object.assign(club, change.requested)
        }
      }
    }

    if ([4, 5].includes(audit.biz_type)) {
      const type =
        audit.biz_type === 4 ? ACTIVITY_TYPE.SPORTS : ACTIVITY_TYPE.VOLUNTEER
      const activity = findActivity(db, type, audit.biz_id)
      activity.status = result === 1 ? 1 : 2
    }
    saveDb(db)
    return clone(auditView(db, audit))
  }

  if (method === 'GET' && path === '/assessments') {
    requireRole(user, [ROLE.ADMIN])
    return clone(
      db.assessments.map((assessment) => ({
        ...assessmentView(db, assessment),
        club: decorateClub(
          db,
          findClub(db, assessment.club_id),
          user,
        ),
      })),
    )
  }

  if (
    parts[0] === 'assessments' &&
    parts[2] === 'review' &&
    method === 'PUT'
  ) {
    requireRole(user, [ROLE.ADMIN])
    const assessment = db.assessments.find(
      (item) => Number(item.assess_id) === Number(parts[1]),
    )
    if (!assessment) throw new Error('考核记录不存在')
    const adminScore = Number(body.admin_score)
    if (!Number.isFinite(adminScore) || adminScore < 1 || adminScore > 5) {
      throw new Error('团委评分必须在1到5分之间')
    }
    const metrics = assessmentMetrics(db, assessment.club_id)
    const components = assessmentComponents(metrics, adminScore)
    Object.assign(assessment, metrics, {
      admin_score: adminScore,
      formula_version: 'V1',
      final_score: weightedAssessmentScore(components),
    })
    assessment.assess_grade =
      assessment.final_score >= 90
        ? '优秀'
        : assessment.final_score >= 80
          ? '合格'
          : assessment.final_score >= 60
            ? '基本合格'
            : '不合格'
    assessment.assess_status = 1
    assessment.reviewer_id = user.student_id
    const linkedAudit = db.audit_records.find(
      (item) =>
        item.biz_type === 3 &&
        Number(item.biz_id) === assessment.assess_id &&
        item.audit_result === 0,
    )
    if (linkedAudit) {
      linkedAudit.audit_result = 1
      linkedAudit.audit_opinion = body.audit_opinion || '考核结果已审定'
      linkedAudit.auditor_id = user.student_id
      linkedAudit.audit_time = dayjs().format('YYYY-MM-DDTHH:mm:ss')
    }
    const latest = db.assessments
      .filter(
        (item) =>
          Number(item.club_id) === Number(assessment.club_id) &&
          item.assess_status === 1 &&
          item.final_score !== null &&
          item.final_score !== undefined,
      )
      .sort((a, b) => b.academic_year.localeCompare(a.academic_year))
      .slice(0, 2)
    const club = findClub(db, assessment.club_id)
    const forcedCancelled =
      latest.length === 2 &&
      latest.every((item) => Number(item.final_score) < 60) &&
      club.status === 'active'
    if (forcedCancelled) {
      club.status = 'cancelled'
      db.club_members
        .filter((item) => Number(item.club_id) === Number(club.club_id))
        .forEach((item) => {
          if ([0, 1].includes(item.join_status)) item.join_status = 2
        })
      const now = dayjs().format('YYYY-MM-DDTHH:mm:ss')
      db.audit_records.push({
        audit_id: nextId(db.audit_records, 'audit_id'),
        biz_type: 2,
        biz_id: club.club_id,
        submitter_id: user.student_id,
        auditor_id: user.student_id,
        audit_result: 1,
        audit_opinion: '连续两个学期考核低于60分，系统强制注销社团。',
        submit_time: now,
        audit_time: now,
      })
    }
    saveDb(db)
    return clone({ ...assessmentView(db, assessment), forced_cancelled: forcedCancelled })
  }

  throw new Error(`Mock API 未实现：${method} ${path}`)
}

export async function mockRequest(method, rawPath, data = null) {
  await new Promise((resolve) => setTimeout(resolve, 180 + Math.random() * 180))
  const url = new URL(rawPath, 'https://mock.clubs.local')
  const db = getDb()

  if (method === 'POST' && url.pathname === '/auth/select') {
    const user = db.users.find(
      (item) => item.student_id === String(data.student_id || '').trim(),
    )
    if (!user) {
      throw new Error('演示身份不存在')
    }
    localStorage.setItem(AUTH_KEY, user.student_id)
    return clone(publicUser(db, user))
  }

  if (method === 'POST' && url.pathname === '/demo/reset') {
    const seed = createSeedData()
    localStorage.setItem(DB_KEY, JSON.stringify(seed))
    localStorage.removeItem(AUTH_KEY)
    return { success: true }
  }

  return clone(
    await routeRequest(method, url.pathname, url.searchParams, data, db),
  )
}

export function getStoredUserId() {
  return localStorage.getItem(AUTH_KEY)
}

export function clearStoredUserId() {
  localStorage.removeItem(AUTH_KEY)
}
