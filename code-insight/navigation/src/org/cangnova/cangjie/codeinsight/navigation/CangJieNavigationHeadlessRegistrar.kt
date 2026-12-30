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
 */

package org.cangnova.cangjie.codeinsight.navigation

import com.intellij.mock.MockProject
import org.cangnova.cangjie.codeinsight.api.navigation.CangJieHierarchyNavigationService

/**
 * 继承与重写导航服务的 headless 装配入口，供 LSP 与无平台测试在 MockProject 中显式注册。
 */
object CangJieNavigationHeadlessRegistrar {
    fun registerProjectServices(project: MockProject) {
        if (project.getService(CangJieHierarchyNavigationService::class.java) == null) {
            project.registerService(
                CangJieHierarchyNavigationService::class.java,
                CangJieHierarchyNavigationServiceImpl(project),
            )
        }
    }
}
