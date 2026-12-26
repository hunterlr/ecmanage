package com.lingxiao.modules.file.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.lingxiao.common.core.config.ConfigProvider;
import com.lingxiao.common.core.domain.PageResult;
import com.lingxiao.common.core.enums.ErrorCode;
import com.lingxiao.common.core.exception.ServiceException;
import com.lingxiao.common.security.util.LoginHelper;
import com.lingxiao.modules.file.config.FileProperties;
import com.lingxiao.modules.file.dto.FileFolderVO;
import com.lingxiao.modules.file.dto.FileVO;
import com.lingxiao.modules.file.entity.SysFile;
import com.lingxiao.modules.file.entity.SysFileFolder;
import com.lingxiao.modules.file.entity.SysFileNameLog;
import com.lingxiao.modules.file.image.ImageProcessor;
import com.lingxiao.modules.file.image.ProcessedImage;
import com.lingxiao.modules.file.mapper.SysFileFolderMapper;
import com.lingxiao.modules.file.mapper.SysFileMapper;
import com.lingxiao.modules.file.mapper.SysFileNameLogMapper;
import com.lingxiao.modules.file.storage.StorageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StreamUtils;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * 文件服务。
 *
 * <p>v1.0 已实现：上传校验、SHA-256 秒传、本地存储、文件库列表、改名留痕、
 * 图片宽高识别、EXIF 剥离 / 方向纠正、缩略图与中图生成。</p>
 *
 * <p>图片处理是“尽力而为”：任何一步失败都回退原图并记日志，绝不让上传整体失败。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FileService {

    private static final DateTimeFormatter MONTH_FORMAT = DateTimeFormatter.ofPattern("yyyy/MM");

    /**
     * 图片素材扩展名，供素材选择器按图片过滤。
     *
     * <p>与上传白名单解耦：这里只用于列表筛选，真正允许上传什么仍由
     * {@code lx.file.allowed-extensions} 决定。</p>
     */
    private static final List<String> IMAGE_EXTENSIONS = Arrays.asList(
            "jpg", "jpeg", "png", "gif", "bmp", "webp", "svg");

    /** 文件库按类型筛选用的扩展名分组；与上传白名单解耦。 */
    private static final List<String> VIDEO_EXTENSIONS = Arrays.asList(
            "mp4", "webm", "mov", "m4v", "avi", "mkv", "flv", "wmv", "mpg", "mpeg", "3gp");
    private static final List<String> AUDIO_EXTENSIONS = Arrays.asList(
            "mp3", "wav", "flac", "aac", "ogg", "m4a", "wma", "amr");
    private static final List<String> DOCUMENT_EXTENSIONS = Arrays.asList(
            "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "md", "csv", "rtf");

    /** 参数设置里的单文件上限（MB）；与 YAML 的 lx.file.max-size-mb 互为兜底。 */
    private static final String CONFIG_UPLOAD_MAX_MB = "sys.file.uploadMaxMb";

    /**
     * 容器 multipart 上限（application.yml：spring.servlet.multipart.max-request-size）。
     *
     * <p>请求进入 Controller 之前就被 Tomcat 限制，参数设置只能在这个范围内调小；
     * 想放开到更大需要先改 YAML 并重启，不能靠改数据库突破。</p>
     */
    private static final long CONTAINER_MAX_MB = 20;

    private final SysFileMapper fileMapper;
    private final SysFileNameLogMapper nameLogMapper;
    private final StorageService storageService;
    private final FileProperties properties;
    private final ImageProcessor imageProcessor;
    private final SysFileFolderMapper folderMapper;

    /**
     * 参数读取器由系统模块提供；系统模块不存在时（裁剪部署）为 null，
     * 此时回退 YAML {@code lx.file.max-size-mb}，不影响启动。
     */
    private final ObjectProvider<ConfigProvider> configProvider;

    /**
     * 上传文件。
     *
     * @param file    multipart 文件
     * @param bizType 业务场景，例如 notice / avatar / common
     * @param remark  人可读描述，可为空
     */
    @Transactional(rollbackFor = Exception.class)
    public FileVO upload(MultipartFile file, String bizType, String remark) {
        return upload(file, bizType, remark, null);
    }

    /**
     * 上传文件到指定目录。
     *
     * @param folderId 目标目录 ID；null 或 0 表示未分类
     */
    @Transactional(rollbackFor = Exception.class)
    public FileVO upload(MultipartFile file, String bizType, String remark, Long folderId) {
        if (file == null || file.isEmpty()) {
            throw new ServiceException(ErrorCode.FILE_UPLOAD_FAILED, "上传文件为空");
        }
        long maxSizeMb = resolveMaxSizeMb();
        if (file.getSize() > maxSizeMb * 1024 * 1024) {
            throw new ServiceException(ErrorCode.FILE_TOO_LARGE,
                    "文件超过 " + maxSizeMb + "MB 限制");
        }

        String originalName = StringUtils.hasText(file.getOriginalFilename())
                ? file.getOriginalFilename() : "unnamed";
        String ext = resolveExtension(originalName);
        if (!isAllowed(ext)) {
            throw new ServiceException(ErrorCode.FILE_TYPE_NOT_ALLOWED, "不允许的文件类型: " + ext);
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw new ServiceException(ErrorCode.FILE_UPLOAD_FAILED, "读取上传文件失败");
        }
        return store(bytes, originalName, ext, file.getContentType(), bizType, remark, normalizeFolderId(folderId), null);
    }

    /**
     * 以字节数组上传文件。
     *
     * <p>供服务端内部转存使用（例如第三方登录头像落地），不经过 multipart；
     * 校验、秒传、图片处理与 {@link #upload(MultipartFile, String, String)} 完全一致。</p>
     *
     * @param bytes        文件内容
     * @param originalName 原始文件名，用于推断扩展名
     * @param mime         内容类型，可为空
     * @param bizType      业务场景，例如 member
     * @param remark       人可读描述，可为空
     */
    @Transactional(rollbackFor = Exception.class)
    public FileVO uploadBytes(byte[] bytes, String originalName, String mime, String bizType, String remark) {
        return uploadBytes(bytes, originalName, mime, bizType, remark, null);
    }

    /** 以字节数组上传到指定目录；folderId 为空或 0 表示未分类。 */
    @Transactional(rollbackFor = Exception.class)
    public FileVO uploadBytes(byte[] bytes, String originalName, String mime, String bizType, String remark, Long folderId) {
        if (bytes == null || bytes.length == 0) {
            throw new ServiceException(ErrorCode.FILE_UPLOAD_FAILED, "上传文件为空");
        }
        long maxSizeMb = resolveMaxSizeMb();
        if (bytes.length > maxSizeMb * 1024 * 1024) {
            throw new ServiceException(ErrorCode.FILE_TOO_LARGE,
                    "文件超过 " + maxSizeMb + "MB 限制");
        }

        String name = StringUtils.hasText(originalName) ? originalName : "unnamed";
        String ext = resolveExtension(name);
        if (!isAllowed(ext)) {
            throw new ServiceException(ErrorCode.FILE_TYPE_NOT_ALLOWED, "不允许的文件类型: " + ext);
        }
        return store(bytes, name, ext, mime, bizType, remark, normalizeFolderId(folderId), null);
    }

    private FileVO store(byte[] bytes, String originalName, String ext, String mime,
                         String bizType, String remark, long folderId, Long derivedFrom) {
        String hash = sha256(bytes);
        SysFile existing = findByHash(hash);
        if (existing != null) {
            // 秒传：同一份文件只存一份，返回已有 fileId
            log.info("命中秒传: hash={}, fileId={}", hash, existing.getFileId());
            return toVO(existing);
        }

        String safeBizType = sanitizeBizType(bizType);
        String uuid = UUID.randomUUID().toString().replace("-", "");
        String fileName = uuid + "." + ext;
        String relativePath = safeBizType + "/" + LocalDate.now().format(MONTH_FORMAT) + "/" + fileName;

        // 图片：重新编码剥离 EXIF / 纠正方向，并生成 thumb / medium；非图片或失败时为 null
        ProcessedImage processed = imageProcessor.process(bytes, ext);
        byte[] mainBytes = processed != null ? processed.getMainBytes() : bytes;

        try (ByteArrayInputStream in = new ByteArrayInputStream(mainBytes)) {
            storageService.store(in, relativePath);
        } catch (IOException e) {
            throw new ServiceException(ErrorCode.FILE_UPLOAD_FAILED, "保存文件失败");
        }

        String thumbPath = storeVariant(relativePath, "thumb",
                processed == null ? null : processed.getThumbBytes(),
                processed == null ? null : processed.getThumbFormat());
        String mediumPath = storeVariant(relativePath, "medium",
                processed == null ? null : processed.getMediumBytes(),
                processed == null ? null : processed.getMediumFormat());

        Long operatorId = safeOperatorId();
        SysFile entity = new SysFile();
        entity.setFileId(IdWorker.getId());
        entity.setStorage(storageService.type());
        entity.setPath(relativePath);
        entity.setUrl("/api/file/" + entity.getFileId());
        entity.setOriginalName(originalName);
        entity.setDisplayName(originalName);
        entity.setFileName(fileName);
        entity.setExt(ext);
        entity.setMime(mime);
        entity.setSize((long) mainBytes.length);
        entity.setWidth(processed == null ? null : processed.getWidth());
        entity.setHeight(processed == null ? null : processed.getHeight());
        entity.setThumbPath(thumbPath);
        entity.setMediumPath(mediumPath);
        entity.setHash(hash);
        entity.setBizType(safeBizType);
        entity.setFolderId(folderId);
        entity.setRemark(remark);
        entity.setRefCount(0);
        entity.setDerivedFrom(derivedFrom);
        entity.setStatus("0");
        entity.setUploaderId(operatorId);
        entity.setCreateBy(operatorId);
        fileMapper.insert(entity);
        return toVO(entity);
    }

    /**
     * 平台后台操作人；服务端后台任务（会员头像转存等）没有平台登录态时返回 null，
     * 不让审计字段阻断上传。
     */
    private Long safeOperatorId() {
        try {
            return LoginHelper.getUserId();
        } catch (RuntimeException e) {
            return null;
        }
    }

    public Resource load(Long fileId) {
        SysFile file = getEntity(fileId);
        return storageService.load(file.getPath());
    }

    /**
     * 解析实际要读取的相对路径。
     *
     * <p>{@code size=thumb|medium} 且变体存在时返回变体；参数为空、取值未知或变体缺失时
     * 一律回退原图。这样前端可以无条件请求 {@code ?size=thumb}，老文件也不会 404。</p>
     */
    public String resolvePath(SysFile file, String size) {
        if ("thumb".equalsIgnoreCase(size) && StringUtils.hasText(file.getThumbPath())) {
            return file.getThumbPath();
        }
        if ("medium".equalsIgnoreCase(size) && StringUtils.hasText(file.getMediumPath())) {
            return file.getMediumPath();
        }
        return file.getPath();
    }

    public Resource loadPath(String relativePath) {
        return storageService.load(relativePath);
    }

    public SysFile getEntity(Long fileId) {
        SysFile file = fileMapper.selectById(fileId);
        if (file == null) {
            throw new ServiceException(ErrorCode.FILE_NOT_FOUND);
        }
        return file;
    }

    public FileVO detail(Long fileId) {
        return toVO(getEntity(fileId));
    }

    /**
     * 文件库分页。
     *
     * @param keyword   匹配 display_name / original_name / remark
     * @param bizType   业务类型，精确匹配
     * @param imageOnly 为 true 时只返回图片扩展名，供素材选择器使用
     */
    public PageResult<FileVO> list(long pageNum, long pageSize, String keyword, String bizType,
                                   Boolean imageOnly, Long folderId, String fileType) {
        Page<SysFile> page = new Page<>(Math.max(pageNum, 1), Math.min(Math.max(pageSize, 1), 100));
        LambdaQueryWrapper<SysFile> wrapper = new LambdaQueryWrapper<SysFile>()
                .eq(StringUtils.hasText(bizType), SysFile::getBizType, bizType)
                .eq(folderId != null, SysFile::getFolderId, folderId == null ? 0L : folderId)
                .in(Boolean.TRUE.equals(imageOnly), SysFile::getExt, IMAGE_EXTENSIONS)
                .and(StringUtils.hasText(keyword), w -> w
                        .like(SysFile::getDisplayName, keyword)
                        .or().like(SysFile::getOriginalName, keyword)
                        .or().like(SysFile::getRemark, keyword))
                .orderByDesc(SysFile::getCreateTime);
        applyFileType(wrapper, fileType);

        Page<SysFile> result = fileMapper.selectPage(page, wrapper);
        PageResult<FileVO> pageResult = new PageResult<>();
        pageResult.setTotal(result.getTotal());
        pageResult.setPageNum(result.getCurrent());
        pageResult.setPageSize(result.getSize());
        pageResult.setRecords(result.getRecords().stream().map(this::toVO).collect(java.util.stream.Collectors.toList()));
        return pageResult;
    }

    /**
     * 改名：只改 display_name，并写一条改名历史。
     */
    @Transactional(rollbackFor = Exception.class)
    public FileVO rename(Long fileId, String newName) {
        SysFile file = getEntity(fileId);
        String oldName = StringUtils.hasText(file.getDisplayName())
                ? file.getDisplayName() : file.getOriginalName();
        String trimmed = newName.trim();
        if (trimmed.equals(oldName)) {
            return toVO(file);
        }

        file.setDisplayName(trimmed);
        fileMapper.updateById(file);

        SysFileNameLog nameLog = new SysFileNameLog();
        nameLog.setFileId(fileId);
        nameLog.setOldName(oldName);
        nameLog.setNewName(trimmed);
        nameLog.setOperatorId(LoginHelper.getUserId());
        nameLog.setOperatorName(LoginHelper.getUsername());
        nameLog.setCreateTime(LocalDateTime.now());
        nameLogMapper.insert(nameLog);

        return toVO(file);
    }

    public List<SysFileNameLog> nameHistory(Long fileId) {
        return nameLogMapper.selectList(new LambdaQueryWrapper<SysFileNameLog>()
                .eq(SysFileNameLog::getFileId, fileId)
                .orderByDesc(SysFileNameLog::getCreateTime));
    }

    /**
     * 解析当前生效的单文件上限。
     *
     * <p>优先级：参数设置 {@code sys.file.uploadMaxMb} &gt; YAML
     * {@code lx.file.max-size-mb}；最终再被容器 multipart 上限截断。
     * 参数值非法（负数 / 0 / 非整数）时回退 YAML，不因为一条脏配置就让上传全挂。</p>
     */
    private long resolveMaxSizeMb() {
        ConfigProvider provider = configProvider.getIfAvailable();
        if (provider == null) {
            return properties.getMaxSizeMb();
        }
        int configured = provider.getIntValue(CONFIG_UPLOAD_MAX_MB, -1);
        if (configured <= 0) {
            return properties.getMaxSizeMb();
        }
        if (configured > CONTAINER_MAX_MB) {
            log.warn("参数 {}={}MB 超过容器 multipart 上限 {}MB，按容器上限生效",
                    CONFIG_UPLOAD_MAX_MB, configured, CONTAINER_MAX_MB);
            return CONTAINER_MAX_MB;
        }
        return configured;
    }

    private SysFile findByHash(String hash) {
        List<SysFile> list = fileMapper.selectList(new LambdaQueryWrapper<SysFile>()
                .eq(SysFile::getHash, hash));
        return list.isEmpty() ? null : list.get(0);
    }

    private boolean isAllowed(String ext) {
        if (!StringUtils.hasText(ext)) {
            return false;
        }
        for (String allowed : properties.getAllowedExtensions().split(",")) {
            if (allowed.trim().equalsIgnoreCase(ext)) {
                return true;
            }
        }
        return false;
    }

    private String resolveExtension(String originalName) {
        int dot = originalName.lastIndexOf('.');
        if (dot < 0 || dot == originalName.length() - 1) {
            return "";
        }
        return originalName.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    /**
     * 业务场景只允许字母、数字、下划线与短横线，防止拼进路径后穿越。
     */
    private String sanitizeBizType(String bizType) {
        if (!StringUtils.hasText(bizType)) {
            return "common";
        }
        String cleaned = bizType.replaceAll("[^a-zA-Z0-9_-]", "");
        return cleaned.isEmpty() ? "common" : cleaned;
    }

    private String sha256(byte[] bytes) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(bytes);
            StringBuilder sb = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 不可用", e);
        }
    }

    /**
     * 保存图片衍生文件；失败只记日志并返回 null，不影响主文件与数据库记录。
     */
    private String storeVariant(String relativePath, String suffix, byte[] content, String format) {
        if (content == null || content.length == 0 || !StringUtils.hasText(format)) {
            return null;
        }
        String path = variantPath(relativePath, suffix, format);
        try (ByteArrayInputStream in = new ByteArrayInputStream(content)) {
            storageService.store(in, path);
            return path;
        } catch (Exception e) {
            log.warn("保存图片变体失败: path={}", path, e);
            return null;
        }
    }

    /**
     * 由主图路径派生变体路径：{@code notice/2026/11/uuid.jpg} →
     * {@code notice/2026/11/uuid_thumb.jpg}。
     */
    private String variantPath(String relativePath, String suffix, String format) {
        int slash = relativePath.lastIndexOf('/');
        int dot = relativePath.lastIndexOf('.');
        String base = dot > slash ? relativePath.substring(0, dot) : relativePath;
        return base + "_" + suffix + "." + format;
    }

    private String variantUrl(Long fileId, String size) {
        return "/api/file/" + fileId + "?size=" + size;
    }

    /* ==================== 文件目录（文件库） ==================== */

    /** 目录列表（带文件数），按排序值、创建时间升序。 */
    public List<FileFolderVO> folders() {
        List<SysFileFolder> folders = folderMapper.selectList(new LambdaQueryWrapper<SysFileFolder>()
                .orderByAsc(SysFileFolder::getSort)
                .orderByAsc(SysFileFolder::getCreateTime));
        List<FileFolderVO> result = new ArrayList<>(folders.size());
        for (SysFileFolder folder : folders) {
            result.add(toFolderVO(folder));
        }
        return result;
    }

    @Transactional(rollbackFor = Exception.class)
    public FileFolderVO createFolder(String name, Integer sort) {
        String trimmed = name == null ? "" : name.trim();
        checkFolderName(trimmed, null);
        SysFileFolder folder = new SysFileFolder();
        folder.setParentId(0L);
        folder.setName(trimmed);
        folder.setSort(sort == null ? 0 : sort);
        folderMapper.insert(folder);
        return toFolderVO(folder);
    }

    @Transactional(rollbackFor = Exception.class)
    public FileFolderVO renameFolder(Long folderId, String name, Integer sort) {
        SysFileFolder folder = getFolder(folderId);
        String trimmed = name == null ? "" : name.trim();
        checkFolderName(trimmed, folderId);
        folder.setName(trimmed);
        if (sort != null) {
            folder.setSort(sort);
        }
        folderMapper.updateById(folder);
        return toFolderVO(folder);
    }

    /**
     * 删除目录：目录下还有文件时拒绝，避免文件变成“找不到归属”的孤儿。
     * 需要先移动文件（或删除文件）再删目录。
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteFolder(Long folderId) {
        getFolder(folderId);
        long count = fileMapper.selectCount(new LambdaQueryWrapper<SysFile>()
                .eq(SysFile::getFolderId, folderId));
        if (count > 0) {
            throw new ServiceException(ErrorCode.BAD_REQUEST,
                    "目录下还有 " + count + " 个文件，请先移走再删除目录");
        }
        folderMapper.deleteById(folderId);
    }

    /** 把文件移动到指定目录；folderId 为空或 0 表示移到「未分类」。 */
    @Transactional(rollbackFor = Exception.class)
    public FileVO move(Long fileId, Long folderId) {
        SysFile file = getEntity(fileId);
        file.setFolderId(normalizeFolderId(folderId));
        fileMapper.updateById(file);
        return toVO(file);
    }

    /* ==================== 图片裁剪 ==================== */

    /**
     * 裁剪图片：生成一份新文件（{@code derived_from} 指向原图），不改原图。
     * 新图沿用原图的业务类型与目录，同样剥离元数据并生成缩略图 / 中图。
     */
    @Transactional(rollbackFor = Exception.class)
    public FileVO crop(Long fileId, int x, int y, int width, int height) {
        SysFile file = getEntity(fileId);
        String display = displayNameOf(file);
        long folderId = file.getFolderId() == null ? 0L : file.getFolderId();
        return doCrop(file, x, y, width, height, file.getBizType(), folderId,
                "裁剪自「" + display + "」", "只有图片支持裁剪");
    }

    /**
     * 裁剪头像（个人中心自助）：不校验 {@code platform:file:upload}，
     * 改头像属于个人自助能力；只允许图片，生成新文件（bizType=avatar、未分类），
     * 前端把新 fileId 写回 {@code sys_user.avatar}，原图不动。
     */
    @Transactional(rollbackFor = Exception.class)
    public FileVO cropAvatar(Long fileId, int x, int y, int width, int height) {
        SysFile file = getEntity(fileId);
        String display = displayNameOf(file);
        return doCrop(file, x, y, width, height, "avatar", 0L,
                "头像裁剪自「" + display + "」", "头像只支持图片文件");
    }

    private String displayNameOf(SysFile file) {
        return StringUtils.hasText(file.getDisplayName()) ? file.getDisplayName() : file.getOriginalName();
    }

    private FileVO doCrop(SysFile file, int x, int y, int width, int height,
                          String bizType, long folderId, String remark, String nonImageMessage) {
        String ext = file.getExt() == null ? "" : file.getExt().toLowerCase(Locale.ROOT);
        if (!IMAGE_EXTENSIONS.contains(ext)) {
            throw new ServiceException(ErrorCode.BAD_REQUEST, nonImageMessage);
        }
        byte[] bytes;
        try {
            bytes = StreamUtils.copyToByteArray(loadPath(file.getPath()).getInputStream());
        } catch (IOException e) {
            throw new ServiceException(ErrorCode.FILE_NOT_FOUND, "读取原图失败");
        }
        byte[] cropped;
        try {
            cropped = imageProcessor.crop(bytes, ext, x, y, width, height);
        } catch (IllegalArgumentException e) {
            throw new ServiceException(ErrorCode.BAD_REQUEST, e.getMessage());
        }
        if (cropped == null || cropped.length == 0) {
            throw new ServiceException(ErrorCode.BAD_REQUEST, "该图片格式不支持裁剪（仅支持 jpg / png / gif / bmp）");
        }
        String newName = stripExtension(displayNameOf(file)) + "-crop." + ext;
        return store(cropped, newName, ext, file.getMime(), bizType, remark, folderId, file.getFileId());
    }

    private long normalizeFolderId(Long folderId) {
        if (folderId == null || folderId <= 0) {
            return 0L;
        }
        getFolder(folderId);
        return folderId;
    }

    private SysFileFolder getFolder(Long folderId) {
        SysFileFolder folder = folderId == null ? null : folderMapper.selectById(folderId);
        if (folder == null) {
            throw new ServiceException(ErrorCode.BAD_REQUEST, "目录不存在或已删除");
        }
        return folder;
    }

    private void checkFolderName(String name, Long excludeFolderId) {
        if (!StringUtils.hasText(name)) {
            throw new ServiceException(ErrorCode.BAD_REQUEST, "目录名称不能为空");
        }
        long count = folderMapper.selectCount(new LambdaQueryWrapper<SysFileFolder>()
                .eq(SysFileFolder::getName, name)
                .ne(excludeFolderId != null, SysFileFolder::getFolderId, excludeFolderId));
        if (count > 0) {
            throw new ServiceException(ErrorCode.BAD_REQUEST, "目录「" + name + "」已存在");
        }
    }

    private FileFolderVO toFolderVO(SysFileFolder folder) {
        FileFolderVO vo = new FileFolderVO();
        vo.setFolderId(folder.getFolderId());
        vo.setName(folder.getName());
        vo.setSort(folder.getSort());
        vo.setCreateTime(folder.getCreateTime());
        vo.setFileCount(fileMapper.selectCount(new LambdaQueryWrapper<SysFile>()
                .eq(SysFile::getFolderId, folder.getFolderId())));
        return vo;
    }

    private String stripExtension(String name) {
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(0, dot) : name;
    }

    /** 文件库按类型筛选：image / video / audio / doc / other；未知类型不筛选。 */
    private void applyFileType(LambdaQueryWrapper<SysFile> wrapper, String fileType) {
        if (!StringUtils.hasText(fileType)) {
            return;
        }
        String type = fileType.trim().toLowerCase(Locale.ROOT);
        if ("other".equals(type)) {
            List<String> known = new ArrayList<>();
            known.addAll(IMAGE_EXTENSIONS);
            known.addAll(VIDEO_EXTENSIONS);
            known.addAll(AUDIO_EXTENSIONS);
            known.addAll(DOCUMENT_EXTENSIONS);
            wrapper.and(w -> w.isNull(SysFile::getExt).or().notIn(SysFile::getExt, known));
            return;
        }
        List<String> exts = null;
        if ("image".equals(type)) {
            exts = IMAGE_EXTENSIONS;
        } else if ("video".equals(type)) {
            exts = VIDEO_EXTENSIONS;
        } else if ("audio".equals(type)) {
            exts = AUDIO_EXTENSIONS;
        } else if ("doc".equals(type)) {
            exts = DOCUMENT_EXTENSIONS;
        }
        if (exts != null) {
            wrapper.in(SysFile::getExt, exts);
        }
    }

    private FileVO toVO(SysFile file) {
        FileVO vo = new FileVO();
        vo.setFileId(file.getFileId());
        vo.setOriginalName(file.getOriginalName());
        vo.setDisplayName(StringUtils.hasText(file.getDisplayName())
                ? file.getDisplayName() : file.getOriginalName());
        vo.setUrl(file.getUrl());
        vo.setThumbUrl(StringUtils.hasText(file.getThumbPath())
                ? variantUrl(file.getFileId(), "thumb") : null);
        vo.setMediumUrl(StringUtils.hasText(file.getMediumPath())
                ? variantUrl(file.getFileId(), "medium") : null);
        vo.setExt(file.getExt());
        vo.setMime(file.getMime());
        vo.setSize(file.getSize());
        vo.setWidth(file.getWidth());
        vo.setHeight(file.getHeight());
        vo.setBizType(file.getBizType());
        vo.setFolderId(file.getFolderId() == null ? 0L : file.getFolderId());
        vo.setRemark(file.getRemark());
        vo.setCreateTime(file.getCreateTime());
        return vo;
    }
}
