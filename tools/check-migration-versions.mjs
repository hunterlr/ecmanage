#!/usr/bin/env node
/**
 * 迁移版本号校验。
 *
 * <p>规则见 docs/05 §7.1：</p>
 * <ul>
 *   <li>版本号在整个 schema 内全局唯一（各模块目录共用一条 Flyway history）；</li>
 *   <li>历史顺序号 V1–V58 保留（含 ecmanage 已用的 V57/V58）；从 v1.4.0 起新迁移一律用 12 位时间戳（yyyyMMddHHmm）
 *       {@code V202612260930__说明.sql}，避免基座与二开项目并行开发时撞号；</li>
 *   <li>只检查 MySQL 主目录 {@code db/migration/<module>/}，PG / DM 平行目录同版本号，不重复校验。</li>
 * </ul>
 *
 * <p>用法：在仓库根执行 {@code node tools/check-migration-versions.mjs}，违规时退出码 1。</p>
 */
import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..')
const MODULES_DIR = path.join(ROOT, 'lx-modules')
/** 基座 v1.4.0 之前已用的顺序号上限，之后的迁移必须用时间戳。 */
const LEGACY_MAX = 58

function walk(dir, out) {
  for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
    const full = path.join(dir, entry.name)
    if (entry.isDirectory()) {
      if (entry.name === 'node_modules' || entry.name === 'target') continue
      walk(full, out)
    } else if (/^V[^_]+__.+\.sql$/.test(entry.name)) {
      out.push(full)
    }
  }
  return out
}

const versions = new Map()
const errors = []

for (const moduleDir of fs.readdirSync(MODULES_DIR)) {
  const migrationRoot = path.join(MODULES_DIR, moduleDir, 'src', 'main', 'resources', 'db', 'migration')
  if (!fs.existsSync(migrationRoot)) continue
  for (const file of walk(migrationRoot, [])) {
    const rel = file.split(path.sep).join('/').replace(ROOT.split(path.sep).join('/') + '/', '')
    const version = path.basename(file).slice(1).split('__')[0]
    const record = versions.get(version) || []
    record.push(rel)
    versions.set(version, record)

    // 时间戳格式（20 开头的 12 位数字 yyyyMMddHHmm）优先；其余纯数字按历史顺序号处理
    if (!/^20\d{10}$/.test(version)) {
      if (/^\d+$/.test(version)) {
        if (Number(version) > LEGACY_MAX) {
          errors.push(`版本号 V${version} 超出历史顺序号范围，新迁移请改用 12 位时间戳（yyyyMMddHHmm）：V202612260930__说明.sql（${rel}）`)
        }
      } else {
        errors.push(`版本号 V${version} 格式不对，新迁移请用 12 位时间戳（yyyyMMddHHmm）：V202612260930__说明.sql（${rel}）`)
      }
    }
  }
}

for (const [version, files] of versions) {
  if (files.length > 1) {
    errors.push(`版本号 V${version} 重复：\n    - ${files.join('\n    - ')}`)
  }
}

if (errors.length) {
  console.error(`迁移版本号校验失败（${errors.length} 项）：`)
  for (const error of errors) console.error('  - ' + error)
  process.exit(1)
}

console.log(`迁移版本号校验通过：共 ${versions.size} 个版本，无重复，新迁移均为时间戳格式。`)
