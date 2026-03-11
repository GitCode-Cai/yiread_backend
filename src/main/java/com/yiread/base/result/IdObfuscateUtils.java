package com.yiread.base.result;

import com.yiread.base.err.ErrCodes;
import com.yiread.base.err.YiReadException;
import org.hashids.Hashids;

public class IdObfuscateUtils {
    private static final int ID_LENGTH = 10;
    private static final Hashids CONVERSATION_ID_HASHER = new Hashids("conversationId", ID_LENGTH);
    private static final Hashids USER_DOC_ID_HASHER = new Hashids("uDocId", ID_LENGTH);
    private static final Hashids ANNOTATION_ID_HASHER = new Hashids("annotationId", ID_LENGTH);
    private static final Hashids NOTE_ID_HASHER = new Hashids("noteId", ID_LENGTH);
    private static final Hashids MESSAGE_ID_HASHER = new Hashids("messageId", ID_LENGTH);
    private static final Hashids VIDEO_ID_HASHER = new Hashids("videoId", ID_LENGTH);
    private static final Hashids FRIEND_APPLY_ID_HASHER = new Hashids("friendApplyId", ID_LENGTH);
    private static final Hashids NOTIFICATION_ID_HASHER = new Hashids("notificationId", ID_LENGTH);

    public static long parseCid(String cIdStr) {
        try {
            return parse(cIdStr, CONVERSATION_ID_HASHER);
        } catch (Exception ex) {
            throw new YiReadException(ErrCodes.ILLEGAL_ARGUMENT, "invalid cid: " + cIdStr);
        }
    }

    public static String obfuscateCid(long cId) {
        return obfuscate(cId, CONVERSATION_ID_HASHER);
    }

    public static long parseUserDocId(String userDocIdStr) {
        try {
            return parse(userDocIdStr, USER_DOC_ID_HASHER);
        } catch (Exception ex) {
            throw new YiReadException(ErrCodes.ILLEGAL_ARGUMENT, "invalid userDocId: " + userDocIdStr);
        }
    }

    public static String obfuscateUserDocId(long uDocId) {
        return obfuscate(uDocId, USER_DOC_ID_HASHER);
    }

    public static long parseNoteId(String noteIdStr) {
        try {
            return parse(noteIdStr, NOTE_ID_HASHER);
        } catch (Exception ex) {
            throw new YiReadException(ErrCodes.ILLEGAL_ARGUMENT, "invalid noteId: " + noteIdStr);
        }
    }

    public static String obfuscateNoteId(long noteId) {
        return obfuscate(noteId, NOTE_ID_HASHER);
    }

    public static long parseAnnotationId(String annotationIdStr) {
        try {
            return parse(annotationIdStr, ANNOTATION_ID_HASHER);
        } catch (Exception ex) {
            throw new YiReadException(ErrCodes.ILLEGAL_ARGUMENT, "invalid annotationId: " + annotationIdStr);
        }
    }

    public static String obfuscateAnnotationId(long annotationId) {
        return obfuscate(annotationId, ANNOTATION_ID_HASHER);
    }

    public static long parseMessageId(String messageIdStr) {
        try {
            return parse(messageIdStr, MESSAGE_ID_HASHER);
        } catch (Exception ex) {
            throw new YiReadException(ErrCodes.ILLEGAL_ARGUMENT, "invalid messageId: " + messageIdStr);
        }
    }

    public static String obfuscateMessageId(long messageId) {
        return obfuscate(messageId, MESSAGE_ID_HASHER);
    }

    public static long parseVideoId(String videoIdStr) {
        try {
            return parse(videoIdStr, VIDEO_ID_HASHER);
        } catch (Exception ex) {
            throw new YiReadException(ErrCodes.ILLEGAL_ARGUMENT, "invalid videoId: " + videoIdStr);
        }
    }

    public static String obfuscateVideoId(long videoId) {
        return obfuscate(videoId, VIDEO_ID_HASHER);
    }

    public static long parseFriendApplyId(String friendApplyIdStr) {
        try {
            return parse(friendApplyIdStr, FRIEND_APPLY_ID_HASHER);
        } catch (Exception ex) {
            throw new YiReadException(ErrCodes.ILLEGAL_ARGUMENT, "invalid friendApplyId: " + friendApplyIdStr);
        }
    }

    public static String obfuscateFriendApplyId(long friendApplyId) {
        return obfuscate(friendApplyId, FRIEND_APPLY_ID_HASHER);
    }

    public static long parseNotificationId(String notificationIdStr) {
        try {
            return parse(notificationIdStr, NOTIFICATION_ID_HASHER);
        } catch (Exception ex) {
            throw new YiReadException(ErrCodes.ILLEGAL_ARGUMENT, "invalid notificationId: " + notificationIdStr);
        }
    }

    public static String obfuscateNotificationId(long notificationId) {
        return obfuscate(notificationId, NOTIFICATION_ID_HASHER);
    }

    private static long parse(String idStr, Hashids hasher) {
        if (idStr == null || idStr.isEmpty()) {
            return 0;
        }
        return hasher.decode(idStr)[0];
    }

    private static String obfuscate(long id, Hashids hasher) {
        if (id == 0) {
            return "";
        }
        return hasher.encode(id);
    }

    public static void main(String[] args) {
        System.out.println(obfuscateUserDocId(67));
//        System.out.println(parseCid("4G6K8onXjE"));
    }
}
