export const VALIDATION_RULES = {
    TITLE_MAX: 200,
    DESCRIPTION_MAX: 1000,
    CODE_MAX: 50,
}

export const ALPHANUMERIC_REGEX = /^[a-zA-Z0-9 .,:;()_\-\n]*$/

export function validateTitle(value) {
    const v = (value || "").trim()

    if (!v) return "Title is required"
    if (v.length > VALIDATION_RULES.TITLE_MAX)
        return `Title cannot exceed ${VALIDATION_RULES.TITLE_MAX} characters`
    if (!ALPHANUMERIC_REGEX.test(v))
        return "Only letters, numbers, spaces, . _ - allowed"

    return null
}

export function validateDescription(value) {
    const v = (value || "").trim()

    if (!v) return "Description is required"
    if (v.length > VALIDATION_RULES.DESCRIPTION_MAX)
        return `Description cannot exceed ${VALIDATION_RULES.DESCRIPTION_MAX} characters`
    if (!ALPHANUMERIC_REGEX.test(v))
        return "Only letters, numbers, spaces, . _ - allowed"

    return null
}

export function validateControlCode(value) {
    const v = (value || "").trim()

    if (!v) return "Control Code is required"
    if (v.length > VALIDATION_RULES.CODE_MAX)
        return `Control Code cannot exceed ${VALIDATION_RULES.CODE_MAX} characters`
    if (!ALPHANUMERIC_REGEX.test(v))
        return "Only letters, numbers, spaces, . _ - allowed"

    return null
}

export function validateComment(value) {

    const v = (value || "").trim()

    if (!v) return "Comment is required"

    if (v.length > 500)
        return "Comment cannot exceed 500 characters"

    if (!ALPHANUMERIC_REGEX.test(v))
        return "Only letters, numbers, spaces allowed"

    return null
}