package app.nexus.core

/** A mistake or obstacle that the user can understand. The interface words it in the user's language. */
enum class Problem {
    NAME_MISSING,
    TITLE_MISSING,
    TAG_NAME_TAKEN,
    QUESTION_MISSING,
    ANSWER_MISSING,
    IMAGE_MISSING,
    TRUE_OR_FALSE_MISSING,
    GAP_MISSING,
    TOO_FEW_CHOICES,
    CHOICE_EMPTY,
    NO_CORRECT_CHOICE,
    DOCUMENT_FORMAT,
    IMAGE_FORMAT,
    FILE_TOO_LARGE,
    FILE_NOT_FOUND,
    FILE_UNREADABLE,
    NOT_A_DOCX,
    DOCX_DAMAGED,
    DOCUMENT_TOO_LARGE,
    PDF_PASSWORD,
    PDF_DAMAGED,
    PDF_COPY_FORBIDDEN,
    PDF_NOT_ON_THIS_ANDROID,
    NO_APP_FOR_FILE,
    DATABASE_TOO_NEW,
    DOCUMENT_WITHOUT_TEXT,
    AI_ADDRESS_INVALID,
    AI_NOT_RUNNING,
    AI_MODEL_NOT_CHOSEN,
    AI_MODEL_MISSING,
    AI_ANSWER_UNUSABLE,
    AI_TIMEOUT,
    AI_OUT_OF_MEMORY,
    AI_FAILED,
}

/** [detail] is the name, model, size limit in MB or technical reason that belongs to the problem. */
open class ProblemException(val problem: Problem, val detail: String = "", cause: Throwable? = null) :
    IllegalArgumentException("$problem $detail".trim(), cause)

class UnsupportedDatabaseVersionException(found: Long, supported: Long) :
    ProblemException(Problem.DATABASE_TOO_NEW, "found $found, supported $supported")
