// SPDX-License-Identifier: GPL-3.0-only
package com.saki.linkdeck.me.update

import androidx.core.content.FileProvider

/**
 * 更新包专用 FileProvider。
 *
 * app 已声明一个 authority 为应用包名加 .fileprovider 的 androidx.core.content.FileProvider；
 * 清单合并器按 android:name 匹配 <provider>，同名元素会被合并，导致
 * meta-data#android.support.FILE_PROVIDER_PATHS@resource 冲突（@xml/filepaths 与 @xml/update_file_paths）。
 * 用独立子类名声明，两个 provider 就是不同元素，各自保留自己的 meta-data。
 */
class UpdateFileProvider : FileProvider()
