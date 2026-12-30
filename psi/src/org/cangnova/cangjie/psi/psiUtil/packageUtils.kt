/*
 * Copyright 2026 LinQingYing. and contributors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * The use of this source code is governed by the Apache License 2.0,
 * which allows users to freely use, modify, and distribute the code,
 * provided they adhere to the terms of the license.
 *
 * The software is provided "as-is", and the authors are not responsible for
 * any damages or issues arising from its use.
 *
 */

package org.cangnova.cangjie.psi.psiUtil

import org.cangnova.cangjie.psi.CjFile
import com.intellij.psi.PsiDirectory
import com.intellij.psi.PsiFile
import org.cangnova.cangjie.name.*

/** 检查文件的显式包名是否匹配当前支持的隐式包名。 */
fun CjFile.packageMatchesDirectoryOrImplicit() =
    packageFqName == getFqNameByDirectory() /*|| packageFqName == parent?.getFqNameWithImplicitPrefix()*/

/**
 * 判断当前PsiFile是否是指定PsiDirectory的子文件
 *
 * 该函数通过不断向上遍历当前文件的父目录，来确定当前文件是否位于指定目录内
 *
 * @param directory 指定的PsiDirectory对象，用于检查当前文件是否是其子文件
 * @return 如果当前文件是指定目录的子文件，则返回true；否则返回false
 */
fun PsiFile.isChildOf(directory: PsiDirectory): Boolean {
    // 从当前文件的父目录开始检查
    var currentDirectory: PsiDirectory? = this.parent

    // 循环直到当前目录为空（即到达文件树的根部）
    while (currentDirectory != null) {
        // 如果当前目录与指定目录的虚拟文件相同，则当前文件是指定目录的子文件
        if (currentDirectory.virtualFile == directory.virtualFile) {
            return true
        }
        // 将当前目录更新为其父目录，继续向上检查
        currentDirectory = currentDirectory.parentDirectory
    }
    // 如果遍历结束都没有找到相同的目录，说明当前文件不是指定目录的子文件
    return false
}

/**
 * 获取当前文件用于目录匹配的全限定名。
 *
 * 当前仓颉项目模型未提供隐式目录包名前缀，因此返回根包。
 */
fun PsiFile.getFqNameByDirectory(): FqName = FqName.ROOT
