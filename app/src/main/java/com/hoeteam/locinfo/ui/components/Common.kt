package com.hoeteam.locinfo.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun LocInfoButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Button(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled
    ) {
        Text(text = text)
    }
}

/**
 * 通用信息卡片组件
 * 为每一组信息提供独立的背景和阴影，增强模块感
 */
@Composable
fun LocInfoCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        shape = MaterialTheme.shapes.medium
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp), // 组内各行文字的间距
            content = content
        )
    }
}

/**
 * 主页内容容器
 * 使用 spacedBy 实现组与组（Card与Card）之间的垂直间隔
 */
@Composable
fun LocInfoColumn(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp), // 核心修改：组间间隔设为 24dp
        horizontalAlignment = Alignment.Start
    ) {
        content()
        
        // 在底部增加额外的留白，防止内容贴底
        Spacer(modifier = Modifier.height(16.dp))
    }
}
