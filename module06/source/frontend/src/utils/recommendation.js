import { HOBBY_TAG_META } from '../constants'

function normalize(value) {
  return String(value ?? '').toLowerCase()
}

function unique(values) {
  return [...new Set(values)]
}

export function decorateRecommendation(entity, tagCodes, activity = false) {
  const tags = Array.isArray(tagCodes) ? tagCodes : []
  const category =
    entity.category
    || entity.club_category
    || (activity && entity.activity_type === 'volunteer' ? '公益实践' : '')
  const searchable = normalize(
    [
      entity.club_name,
      entity.title,
      entity.category,
      entity.club_category,
      entity.intro,
      entity.content,
      entity.location,
      entity.activity_type_label,
    ].join(' '),
  )

  let score = 0
  const matchedTags = []
  const tagThreshold = activity ? 12 : 25
  for (const code of tags) {
    const hobby = HOBBY_TAG_META[code]
    if (!hobby) continue
    let tagScore = 0
    if (category && hobby.categories.includes(category)) {
      tagScore += activity ? 5 : 30
    }
    const keywordHits = hobby.keywords.filter((keyword) =>
      searchable.includes(normalize(keyword)),
    )
    if (keywordHits.length) {
      tagScore += Math.min(
        keywordHits.length * (activity ? 24 : 12),
        activity ? 48 : 36,
      )
    }
    score += tagScore
    if (tagScore >= tagThreshold) matchedTags.push(hobby.label)
  }

  const labels = unique(matchedTags)
  const recommended = score >= tagThreshold
  return {
    ...entity,
    recommendation_score: score,
    recommendation_tags: labels,
    recommendation_reason: recommended && labels.length
      ? `匹配你的兴趣：${labels.join('、')}`
      : '',
    recommended,
  }
}

export function rankByRecommendation(items, tagCodes, { activity = false } = {}) {
  return items
    .map((item) => decorateRecommendation(item, tagCodes, activity))
    .sort((left, right) => right.recommendation_score - left.recommendation_score)
}
