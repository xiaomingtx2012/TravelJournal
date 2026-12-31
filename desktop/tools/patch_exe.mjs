/**
 * 给打包好的 exe 打图标与版本信息（纯 JS，不依赖 wine）。
 * 用法：node tools/patch_exe.mjs <exe 路径> <ico 路径>
 */
import fs from 'node:fs'
import { NtExecutable, NtExecutableResource, Resource, Data } from 'resedit'

const [, , exePath, icoPath] = process.argv
if (!exePath || !icoPath) {
  console.error('用法: node tools/patch_exe.mjs <exe> <ico>')
  process.exit(1)
}

const exe = NtExecutable.from(fs.readFileSync(exePath), { ignoreCert: true })
const res = NtExecutableResource.from(exe)

// ---- 图标 ----
const iconFile = Data.IconFile.from(fs.readFileSync(icoPath))
const icons = iconFile.icons.map((i) => i.data)
const groups = res.entries.filter((e) => e.type === 14)
if (!groups.length) {
  console.warn('未找到图标资源组，跳过图标替换')
} else {
  for (const g of groups) {
    Resource.IconGroupEntry.replaceIconsForResource(res.entries, g.id, g.lang, icons)
  }
}

// ---- 版本信息 ----
const pkg = JSON.parse(fs.readFileSync(new URL('../package.json', import.meta.url), 'utf8'))
const version = pkg.version
const strings = {
  FileDescription: pkg.description || pkg.productName,
  ProductName: pkg.productName,
  CompanyName: pkg.author || '',
  LegalCopyright: `Copyright © ${new Date().getFullYear()} ${pkg.author || ''}`,
  InternalName: pkg.productName,
  OriginalFilename: `${pkg.productName}.exe`,
  FileVersion: version,
  ProductVersion: version
}
const vis = Resource.VersionInfo.fromEntries(res.entries)
for (const vi of vis) {
  const langs = vi.getAllLanguagesForStringValues()
  const targets = langs.length ? langs : [{ lang: 1033, codepage: 1200 }]
  for (const tr of targets) vi.setStringValues(tr, strings, false)
  vi.setFileVersion(version)
  vi.setProductVersion(version)
  vi.outputToResourceEntries(res.entries)
}

res.outputResource(exe)
fs.writeFileSync(exePath, Buffer.from(exe.generate()))
console.log(`已写入图标与版本信息 → ${exePath}`)
