package com.yiread.biz.friend.web;

import com.yiread.base.err.ErrCodes;
import com.yiread.base.err.YiReadException;
import com.yiread.base.result.IdObfuscateUtils;
import com.yiread.base.result.Result;
import com.yiread.base.web.RequestInfo;
import com.yiread.biz.document.biz.DocumentManager;
import com.yiread.biz.friend.biz.FriendManager;
import com.yiread.biz.user.biz.UserManager;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping(value = "/friend", consumes = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "friend", description = "好友关系接口")
public class FriendController {

    private final FriendManager friendManager;
    private final UserManager userManager;
    private final DocumentManager documentManager;

    public FriendController(FriendManager friendManager, UserManager userManager, DocumentManager documentManager) {
        this.friendManager = friendManager;
        this.userManager = userManager;
        this.documentManager = documentManager;
    }

    @PostMapping("/invite_link")
    @Operation(summary = "生成邀请链接", description = "生成好友邀请链接与签名token")
    public Result<InviteLinkResp> inviteLink() {
        String userId = RequestInfo.getUserIdOrThrow();
        FriendManager.InviteLinkResult result = this.friendManager.createInviteLink(userId);
        return Result.success(new InviteLinkResp(
                result.inviteLink(),
                result.inviteToken(),
                result.expireAt().toEpochMilli()
        ));
    }

    @PostMapping("/invite_preview")
    @Operation(summary = "邀请预览", description = "根据邀请token预览邀请人信息，并返回当前用户是否可发申请")
    public Result<InvitePreviewResp> invitePreview(@Valid @RequestBody InvitePreviewReq req) {
        String userIdOrNull = RequestInfo.getUserIdOrNull();
        FriendManager.InvitePreviewResult result = this.friendManager.previewInvite(req.getInviteToken(), userIdOrNull);
        return Result.success(new InvitePreviewResp(
                result.inviterNick(),
                result.inviterAvatar(),
                result.canApply(),
                result.reason()
        ));
    }

    @PostMapping("/apply")
    @Operation(summary = "发送好友申请", description = "用户手动点击发送申请时调用，接口幂等")
    public Result<ApplyResp> apply(@Valid @RequestBody ApplyReq req) {
        String userId = RequestInfo.getUserIdOrThrow();
        FriendManager.ApplyResult result = this.friendManager.apply(userId, req.getInviteToken(), req.getRemark());
        return Result.success(new ApplyResp(result.state().name()));
    }

    @PostMapping("/apply_inbox")
    @Operation(summary = "申请列表", description = "查询收到的和发出的好友申请（所有状态）")
    public Result<ApplyInboxResp> applyInbox() {
        String userId = RequestInfo.getUserIdOrThrow();
        FriendManager.ApplyListResult result = this.friendManager.listApplyInbox(userId);
        return Result.success(new ApplyInboxResp(
                result.received().stream()
                        .map(a -> new ApplyInboxResp.ReceivedItem(
                                IdObfuscateUtils.obfuscateFriendApplyId(a.applyId()),
                                a.fromUserId(),
                                a.fromUserNick(),
                                a.fromUserAvatar(),
                                a.remark(),
                                a.status().name(),
                                a.timeCreated() == null ? 0 : a.timeCreated().toEpochMilli()))
                        .toList(),
                result.sent().stream()
                        .map(a -> new ApplyInboxResp.SentItem(
                                IdObfuscateUtils.obfuscateFriendApplyId(a.applyId()),
                                a.toUserId(),
                                a.toUserNick(),
                                a.toUserAvatar(),
                                a.remark(),
                                a.status().name(),
                                a.timeCreated() == null ? 0 : a.timeCreated().toEpochMilli()))
                        .toList()));
    }

    @PostMapping("/apply_decide")
    @Operation(summary = "处理好友申请", description = "同意或拒绝收到的好友申请")
    public Result<ApplyDecideResp> applyDecide(@Valid @RequestBody ApplyDecideReq req) {
        String userId = RequestInfo.getUserIdOrThrow();
        long applyId = IdObfuscateUtils.parseFriendApplyId(req.getApplyId());

        FriendManager.DecideAction action;
        try {
            action = FriendManager.DecideAction.valueOf(req.getAction().trim().toUpperCase());
        } catch (Exception ex) {
            throw new YiReadException(ErrCodes.ILLEGAL_ARGUMENT, "invalid action: " + req.getAction());
        }

        FriendManager.ApplyDecideResult result = this.friendManager.decideApply(userId, applyId, action);
        return Result.success(new ApplyDecideResp(result.state().name()));
    }

    @PostMapping("/study_nudge")
    @Operation(summary = "问他学了么", description = "向好友发送学习提醒通知")
    public Result<Void> studyNudge(@Valid @RequestBody StudyNudgeReq req) {
        String userId = RequestInfo.getUserIdOrThrow();
        this.friendManager.sendStudyNudge(userId, req.getFriendUserId());
        return Result.success(null);
    }

    @PostMapping("/list")
    @Operation(summary = "好友列表", description = "查询当前用户好友列表和在线状态")
    public Result<FriendListResp> list() {
        String userId = RequestInfo.getUserIdOrThrow();
        List<FriendManager.FriendListItem> friends = this.friendManager.listFriends(userId);
        List<String> friendIds = friends.stream().map(FriendManager.FriendListItem::friendUserId).toList();

        Map<String, UserManager.PresenceSnapshot> presenceMap = this.userManager.getPresenceSnapshots(friendIds);
        Map<String, UserManager.FriendStudyInfo> studyInfoMap = this.userManager.getFriendStudyInfoBatch(friendIds);
        Map<String, List<DocumentManager.CommonDoc>> commonDocsMap =
                this.documentManager.getCommonDocsBatch(userId, friendIds);

        return Result.success(new FriendListResp(friends.stream()
                .map(r -> {
                    UserManager.PresenceSnapshot snap = presenceMap.getOrDefault(
                            r.friendUserId(), UserManager.PresenceSnapshot.offlineDefault());
                    UserManager.FriendStudyInfo si = studyInfoMap.get(r.friendUserId());
                    FriendListResp.StudyInfo studyDTO = si == null ? null : new FriendListResp.StudyInfo(
                            si.last24hMinutes(), si.last24hPublic(),
                            si.last3dMinutes(),  si.last3dPublic(),
                            si.last7dMinutes(),  si.last7dPublic(),
                            si.last30dMinutes(), si.last30dPublic(),
                            si.totalMinutes(),   si.totalPublic());
                    List<FriendListResp.CommonBook> commonBooks = commonDocsMap
                            .getOrDefault(r.friendUserId(), List.of())
                            .stream()
                            .map(cd -> new FriendListResp.CommonBook(
                                    IdObfuscateUtils.obfuscateUserDocId(cd.userDocId()),
                                    cd.title(),
                                    cd.coverUrl()))
                            .toList();
                    Long lastSeenAtMs = snap.lastSeenAt() != null ? snap.lastSeenAt().toEpochMilli() : null;
                    return new FriendListResp.Item(
                            r.friendUserId(),
                            r.nick(),
                            r.avatar(),
                            snap.online(),
                            lastSeenAtMs,
                            studyDTO,
                            commonBooks);
                })
                .toList()));
    }
}
