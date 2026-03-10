# Elasticsearch 核心原理 — 面试复习手册

---

## 一、Elasticsearch 概述

### 1.1 什么是 Elasticsearch

Elasticsearch（简称 ES）是一个基于 **Apache Lucene** 构建的开源分布式搜索和分析引擎。它提供了一个分布式、多租户的全文搜索引擎，具备 RESTful API 接口，能够近实时（NRT, Near Real-Time）地存储、搜索和分析海量数据。

### 1.2 核心特性

| 特性 | 说明 |
|------|------|
| **全文搜索** | 基于倒排索引，支持复杂的全文检索、模糊匹配、高亮显示等 |
| **近实时（NRT）** | 文档从写入到可搜索的延迟约 1 秒（默认 refresh_interval），而非实时 |
| **分布式** | 天然支持集群部署，自动分片与副本，具备高可用和水平扩展能力 |
| **RESTful API** | 所有操作通过 HTTP + JSON 完成，语言无关，易于集成 |
| **Schema Free** | 支持动态映射（Dynamic Mapping），写入文档时自动推断字段类型 |
| **聚合分析** | 强大的聚合能力，可以用于日志分析、BI 报表等数据分析场景 |

### 1.3 与传统数据库（MySQL）的对比

| 对比维度 | MySQL | Elasticsearch |
|----------|-------|---------------|
| **检索方式** | B+Tree 索引 + LIKE 模糊查询 | 倒排索引 + 全文检索 |
| **模糊查询性能** | `LIKE '%关键词%'` 无法命中索引，全表扫描，性能差 | 通过倒排索引直接定位包含关键词的文档，性能极高 |
| **数据一致性** | 强一致性（ACID 事务） | 最终一致性（近实时） |
| **写入性能** | 中等，受限于事务和索引维护 | 高吞吐写入（批量写入场景下极快） |
| **复杂查询** | 支持 JOIN、子查询、事务 | 不支持 JOIN，适合单表宽表查询 |
| **使用场景** | 业务主数据存储、事务处理 | 全文搜索、日志分析、数据分析 |

> **面试要点**：ES 不是用来替代 MySQL 的，而是互补关系。MySQL 是数据的主存储（Source of Truth），ES 用于加速搜索和分析场景。典型架构是 MySQL 存储业务数据 + ES 做搜索服务。

### 1.4 核心概念映射

| Elasticsearch | 关系型数据库（MySQL） | 说明 |
|---------------|----------------------|------|
| **Index**（索引） | Database（数据库） | ES 7.x 开始一个 Index 对应一种类型的文档 |
| **Type**（类型） | Table（表） | **ES 7.x 已废弃**，ES 8.x 完全移除 |
| **Document**（文档） | Row（行） | JSON 格式的一条数据记录 |
| **Field**（字段） | Column（列） | 文档中的每一个 key-value 对 |
| **Mapping**（映射） | Schema（表结构） | 定义字段的类型、分词器等 |
| **Shard**（分片） | 分区（Partition） | 数据的水平拆分单元 |

---

## 二、倒排索引

### 2.1 正排索引 vs 倒排索引

**正排索引（Forward Index）**：

```
文档 ID  →  文档内容
Doc1    →  "Java 是一种编程语言"
Doc2    →  "Python 也是一种编程语言"
Doc3    →  "Java 和 Python 都很流行"
```

- 特点：通过文档 ID 找到文档内容，就像按行号查表
- 查询方式：要搜索包含"Java"的文档，需要**逐个遍历所有文档内容**，效率极低

**倒排索引（Inverted Index）**：

```
词项(Term)   →  文档 ID 列表(Posting List)
"Java"      →  [Doc1, Doc3]
"Python"    →  [Doc2, Doc3]
"编程语言"   →  [Doc1, Doc2]
"流行"      →  [Doc3]
```

- 特点：通过关键词直接定位包含该词的文档列表
- 查询方式：搜索"Java"时，直接查倒排索引得到 `[Doc1, Doc3]`，**无需遍历所有文档**

> **面试要点**：这就是为什么 ES 的全文搜索性能远超 MySQL 的 `LIKE '%keyword%'`。MySQL 的 LIKE 前缀通配查询无法命中 B+Tree 索引，只能全表扫描。而 ES 通过倒排索引能在 O(1) 或 O(log n) 复杂度内定位目标文档。

### 2.2 倒排索引的完整结构

一个完整的倒排索引由以下部分组成：

#### （1）Term Dictionary（词项字典）

- 存储所有经过分词后得到的**词项（Term）**
- 按字典序排列，支持二分查找
- 数据量大时放在磁盘上

#### （2）Term Index（词项索引）

- 词项字典可能非常大，不能全部加载到内存
- Term Index 是词项字典的**索引的索引**，使用 **FST（Finite State Transducer，有限状态转换器）** 数据结构
- FST 的特点：
  - 极高的压缩比，可以常驻内存
  - 通过前缀匹配快速定位 Term Dictionary 中的 Block
  - 类似于字典树（Trie），但更省空间

```
查找流程：
Term Index (内存, FST)
    ↓ 前缀定位 Block
Term Dictionary (磁盘, 分 Block 存储)
    ↓ Block 内二分查找
Posting List (磁盘)
    ↓ 获取文档 ID 列表
```

#### （3）Posting List（倒排列表）

每个 Term 对应一个 Posting List，其中每个 Posting 包含：

| 信息 | 说明 | 用途 |
|------|------|------|
| **DocId** | 文档编号 | 定位文档 |
| **TF（Term Frequency）** | 词项在该文档中出现的次数 | 相关性评分 |
| **Position** | 词项在文档中出现的位置 | 短语查询（phrase query） |
| **Offset** | 词项在文档中的起止偏移量 | 搜索结果高亮 |

**Posting List 的压缩技术**：

- **FOR（Frame Of Reference）**：对有序的 DocId 列表进行增量编码后压缩，大幅减少存储空间
- **Roaring Bitmaps**：用于 filter 场景下的 DocId 集合的交并集操作，效率极高

### 2.3 倒排索引构建流程

```
原始文档
  ↓
文本提取（获取需要索引的字段内容）
  ↓
分析器处理（Analyzer）
  ├── Character Filter（字符过滤，如去除 HTML 标签）
  ├── Tokenizer（分词，拆分为词项）
  └── Token Filter（词项过滤，如转小写、去停用词、同义词扩展）
  ↓
生成词项（Term）
  ↓
建立词项 → 文档 ID 的映射关系
  ↓
写入倒排索引
```

> **面试要点**：ES 中每个字段都可以有自己的倒排索引。text 类型字段会经过分词建立倒排索引，keyword 类型字段不分词，整个值作为一个 Term。

---

## 三、分词器（Analyzer）

### 3.1 分词器的组成

一个完整的 Analyzer 由三部分**按顺序**组成：

```
Character Filters  →  Tokenizer  →  Token Filters
（字符过滤器）        （分词器）     （词项过滤器）
```

| 组件 | 作用 | 示例 |
|------|------|------|
| **Character Filters** | 在分词前对原始文本进行预处理 | 去除 HTML 标签（`html_strip`）、字符映射替换 |
| **Tokenizer** | 将文本拆分为一个个词项（Token） | 按空格拆分、按标点拆分、按中文语义拆分 |
| **Token Filters** | 对分词后的词项进行加工处理 | 转小写（`lowercase`）、去停用词（`stop`）、词干提取（`stemmer`）、同义词扩展 |

### 3.2 内置分词器

| 分词器 | 说明 | 示例输入 → 输出 |
|--------|------|-----------------|
| **Standard** | 默认分词器，按 Unicode 文本分割算法分词，转小写，支持中文单字分词 | `"Hello World"` → `[hello, world]` |
| **Simple** | 按非字母字符分割，转小写 | `"Hello-World 123"` → `[hello, world]` |
| **Whitespace** | 仅按空白字符分割，不转小写 | `"Hello World"` → `[Hello, World]` |
| **Stop** | 类似 Simple，但额外去除停用词（a, the, is 等） | `"The quick fox"` → `[quick, fox]` |
| **Keyword** | 不分词，将整个输入作为一个词项输出 | `"Hello World"` → `[Hello World]` |
| **Pattern** | 按正则表达式分割 | 可自定义分割规则 |
| **Language** | 特定语言的分词器（english, german 等） | 支持词干提取等语言特性 |

### 3.3 中文分词

ES 内置的 Standard 分词器对中文只能做**单字分词**（逐字切分），无法进行语义分词：

```
Standard 分词 "Java编程思想" → ["java", "编", "程", "思", "想"]  ❌ 不理想
```

#### IK Analyzer（最常用的中文分词器）

IK 分词器提供两种分词模式：

| 模式 | 说明 | 示例 |
|------|------|------|
| **ik_max_word** | 最细粒度切分，会穷尽所有可能的组合 | `"中华人民共和国"` → `[中华人民共和国, 中华人民, 中华, 华人, 人民共和国, 人民, 共和国, 共和, 国]` |
| **ik_smart** | 最粗粒度切分，不会产生歧义的分词 | `"中华人民共和国"` → `[中华人民共和国]` |

**使用建议**：
- **索引时**使用 `ik_max_word`（召回率高，确保能搜到）
- **搜索时**使用 `ik_smart`（精确度高，减少干扰）

```json
PUT /my_index
{
  "mappings": {
    "properties": {
      "title": {
        "type": "text",
        "analyzer": "ik_max_word",
        "search_analyzer": "ik_smart"
      }
    }
  }
}
```

#### 自定义词典

IK 支持通过配置文件添加自定义词典，用于处理新词、专业术语：

```xml
<!-- IKAnalyzer.cfg.xml -->
<properties>
    <entry key="ext_dict">custom_dict.dic</entry>       <!-- 扩展词典 -->
    <entry key="ext_stopwords">stop_words.dic</entry>    <!-- 停用词典 -->
    <entry key="remote_ext_dict">http://xxx/dict</entry> <!-- 远程词典（热更新） -->
</properties>
```

### 3.4 分词器选择建议

| 场景 | 推荐分词器 | 原因 |
|------|-----------|------|
| 英文全文搜索 | Standard / English | 支持词干提取和停用词 |
| 中文全文搜索 | IK（ik_max_word + ik_smart） | 中文语义分词效果好 |
| 精确匹配（如订单号、手机号） | Keyword（或字段类型直接用 keyword） | 不需要分词 |
| 邮箱、URL | 自定义分词器（Pattern / UAX URL Email） | 避免被错误拆分 |
| 拼音搜索 | pinyin 分词器 | 支持中文拼音检索 |

---

## 四、分布式架构

### 4.1 集群、节点、分片

#### 整体架构层次

```
Cluster（集群）
  └── Node（节点，一个 ES 实例）
       └── Index（索引）
            └── Shard（分片，Lucene 实例）
                 └── Segment（段，不可变的倒排索引文件）
```

#### 主分片与副本分片

| 类型 | 说明 |
|------|------|
| **Primary Shard（主分片）** | 数据的原始分片，负责处理索引（写入）请求。**主分片数量在索引创建时确定，之后不可更改** |
| **Replica Shard（副本分片）** | 主分片的拷贝，提供数据冗余和读取负载均衡。副本数量可以动态调整 |

```
Index: my_index (3 Primary + 1 Replica = 6 个分片)

Node-1              Node-2              Node-3
┌──────────────┐   ┌──────────────┐   ┌──────────────┐
│ P0 (Primary) │   │ P1 (Primary) │   │ P2 (Primary) │
│ R1 (Replica) │   │ R2 (Replica) │   │ R0 (Replica) │
└──────────────┘   └──────────────┘   └──────────────┘
```

> **面试要点**：主分片和其副本分片**不会分配在同一个节点上**，这保证了当某个节点故障时数据不会丢失。如果集群只有一个节点，副本分片将处于 unassigned 状态。

#### 为什么主分片数不可更改

- 文档路由公式：`shard = hash(routing) % number_of_primary_shards`
- 如果主分片数改变，已有文档的路由结果将会变化，导致找不到文档
- 如果需要调整主分片数，只能通过 **Reindex** 或 **Split/Shrink API** 迁移数据到新索引

### 4.2 节点角色

| 角色 | 配置 | 职责 | 建议 |
|------|------|------|------|
| **Master Node** | `node.master: true` | 管理集群元数据（索引创建/删除、分片分配）、集群状态变更 | 生产环境至少 3 个专职 Master 节点（奇数个防脑裂） |
| **Data Node** | `node.data: true` | 存储数据、执行 CRUD、搜索、聚合等数据操作 | 资源消耗最大，按数据量规划，建议高配机器 |
| **Coordinating Node** | 默认所有节点 | 接收客户端请求，将请求路由到对应分片，汇总结果返回客户端 | 高负载时可设置专职协调节点（所有角色都关闭的节点） |
| **Ingest Node** | `node.ingest: true` | 在文档写入前进行预处理（Pipeline），如字段提取、数据转换、GeoIP 解析 | 类似 Logstash 的功能，轻量级数据预处理 |
| **Machine Learning Node** | `node.ml: true` | 运行机器学习作业（付费功能） | 仅在使用 ML 功能时启用 |

#### 生产环境节点规划建议

```
集群规模：中等（日增数据 10GB 级别）

Master Node × 3（专职，低配即可，4C 8G）
  → 仅负责集群管理，关闭 data/ingest 角色

Data Node × N（根据数据量计算，高配，16C 64G + SSD）
  → 负责数据存储和查询

Coordinating Node × 2（中配，8C 16G）
  → 负责请求路由和结果汇总，承担查询压力
```

### 4.3 分片路由

当写入或查询一个文档时，ES 需要确定该文档位于哪个分片：

```
shard = hash(routing) % number_of_primary_shards
```

| 参数 | 说明 |
|------|------|
| `routing` | 路由值，默认为文档的 `_id`，可自定义 |
| `hash()` | 哈希函数（MurmurHash3） |
| `number_of_primary_shards` | 主分片数量 |

**自定义路由的应用场景**：
- 将同一用户的文档路由到同一分片，避免跨分片查询
- 多租户场景下按租户 ID 路由

```json
// 写入时指定路由
PUT /my_index/_doc/1?routing=user_123
{
  "user_id": "user_123",
  "content": "..."
}
```

---

## 五、写入流程

### 5.1 单文档写入的完整流程

```
┌─────────┐
│  Client  │
└────┬─────┘
     │ ① 发送写入请求
     ▼
┌──────────────────┐
│ Coordinating Node │  ② 根据路由公式计算目标分片
└────────┬─────────┘
         │ ③ 转发到主分片所在节点
         ▼
┌─────────────────┐
│  Primary Shard   │  ④ 主分片执行写入
└────────┬────────┘
         │ ⑤ 并行同步到所有副本分片
    ┌────┴────┐
    ▼         ▼
┌────────┐ ┌────────┐
│Replica1│ │Replica2│  ⑥ 副本分片写入完成
└────┬───┘ └────┬───┘
     └────┬─────┘
          │ ⑦ 所有副本确认后
          ▼
┌──────────────────┐
│ Coordinating Node │  ⑧ 返回成功响应给客户端
└──────────────────┘
```

**写入一致性控制（`wait_for_active_shards`）**：
- `1`：只需主分片写入成功（最快，但可能丢数据）
- `all`：所有分片（包括副本）写入成功（最慢，最安全）
- `quorum`（默认）：大多数分片写入成功

### 5.2 主分片内部写入机制

这是 ES 近实时搜索的核心原理，也是高频面试考点：

```
① Write
   文档写入 Index Buffer（内存缓冲区）
   同时写入 Translog（事务日志，写磁盘）
       ↓
② Refresh（默认每 1 秒执行一次）
   Index Buffer → 生成新的 Segment（内存中，操作系统文件缓存）
   此时文档变为可搜索状态
   Translog 不清除
       ↓
③ Flush（默认每 30 分钟或 Translog 达到 512MB 时触发）
   内存中的 Segment → fsync 持久化到磁盘
   清空 Translog
       ↓
④ Segment Merge（后台持续进行）
   多个小 Segment → 合并为大 Segment
   合并时物理删除标记为删除的文档
```

#### 各组件详解

**Index Buffer（索引缓冲区）**：
- JVM 堆内存的一部分，默认为堆内存的 10%
- 新写入的文档先暂存在这里
- 文档在 Buffer 中**不可搜索**

**Translog（事务日志）**：
- 类似 MySQL 的 redo log，保证数据可靠性
- 每次写操作都会**先写 Translog**（追加写入，性能高）
- 节点重启时通过 Translog 恢复未持久化的数据
- 默认每 5 秒 fsync 一次（也可配置为每次请求都 fsync）

**Segment（段）**：
- Lucene 最小的索引单元，**一旦生成不可修改**（immutable）
- 每次 refresh 生成一个新 Segment
- 不可变性带来的好处：不需要锁、可以被缓存、方便压缩
- 不可变性带来的问题：删除和更新不会真正修改文档，只是标记删除

**Segment Merge（段合并）**：
- 后台线程持续将小 Segment 合并为大 Segment
- 合并过程中**物理删除**被标记为删除的文档
- 减少 Segment 数量，提升搜索性能
- 合并过程消耗 I/O 和 CPU，需要关注性能影响

### 5.3 Refresh vs Flush 对比

| 操作 | Refresh | Flush |
|------|---------|-------|
| **触发频率** | 默认每 1 秒 | 默认每 30 分钟或 Translog ≥ 512MB |
| **做了什么** | Index Buffer → Segment（文件缓存） | Segment → fsync 到磁盘 + 清空 Translog |
| **目的** | 使新文档可搜索 | 确保数据持久化到磁盘 |
| **性能影响** | 较小 | 较大（涉及磁盘 I/O） |
| **数据安全** | Segment 仍在内存中，宕机可能丢失 | 数据已持久化，Translog 是恢复保障 |

> **面试要点**：ES 的"近实时"就是因为默认 1 秒的 refresh 间隔。文档写入后最多 1 秒后才可搜索。如果需要写入后立即可搜索，可以手动调用 `_refresh` API，但频繁 refresh 会影响写入性能。

```json
// 手动 refresh
POST /my_index/_refresh

// 调整 refresh 间隔（批量写入时可以临时关闭）
PUT /my_index/_settings
{
  "index.refresh_interval": "30s"   // 批量导入时设为 "-1" 可关闭
}
```

---

## 六、查询流程

ES 的分布式查询分为两个阶段：**Query Phase（查询阶段）** 和 **Fetch Phase（取回阶段）**。

### 6.1 Query Phase（查询阶段）

```
┌─────────┐
│  Client  │
└────┬─────┘
     │ ① 发送搜索请求
     ▼
┌──────────────────┐
│ Coordinating Node │  ② 将请求广播到索引的所有分片（每个分片选一个副本）
└────────┬─────────┘
    ┌────┼────┐
    ▼    ▼    ▼
  Shard0 Shard1 Shard2   ③ 每个分片在本地执行查询
    │    │    │           返回匹配文档的 DocId + 排序值（轻量结果）
    └────┼────┘
         ▼
┌──────────────────┐
│ Coordinating Node │  ④ 汇总所有分片的结果，全局排序，取 TOP N
└──────────────────┘
```

**关键点**：
- 每个分片返回的是 `from + size` 条结果（而不仅仅是 `size` 条）
- 协调节点需要对所有分片返回的结果做全局排序

### 6.2 Fetch Phase（取回阶段）

```
┌──────────────────┐
│ Coordinating Node │  ⑤ 根据全局排序结果，确定需要的文档 ID
└────────┬─────────┘
         │ ⑥ 向相关分片发起 multi_get 请求
    ┌────┼────┐
    ▼    ▼    ▼
  Shard0 Shard1 Shard2   ⑦ 返回完整的文档内容（_source）
    │    │    │
    └────┼────┘
         ▼
┌──────────────────┐
│ Coordinating Node │  ⑧ 组装最终结果，返回给客户端
└──────────────────┘
```

### 6.3 相关性评分

ES 使用相关性评分（`_score`）来衡量文档与查询的匹配程度。

#### TF-IDF（早期版本默认）

| 因子 | 全称 | 含义 |
|------|------|------|
| **TF** | Term Frequency | 词项在文档中出现的频率越高，得分越高 |
| **IDF** | Inverse Document Frequency | 词项在所有文档中出现的频率越低（越稀有），得分越高 |

#### BM25（ES 5.x+ 默认）

BM25（Best Matching 25）是 TF-IDF 的改进版本：

```
score(D, Q) = Σ IDF(qi) × [ f(qi, D) × (k1 + 1) ] / [ f(qi, D) + k1 × (1 - b + b × |D| / avgdl) ]
```

| 参数 | 说明 | 默认值 |
|------|------|--------|
| `k1` | 控制词频饱和度，TF 增长到一定程度后得分不再显著增长 | 1.2 |
| `b` | 控制文档长度归一化的程度，b=0 不考虑长度，b=1 完全归一化 | 0.75 |

**BM25 相对于 TF-IDF 的改进**：
- TF-IDF 中词频没有上限，一个词出现 1000 次比 100 次得分高很多
- BM25 中词频有饱和曲线，出现到一定次数后效果递减（更合理）
- BM25 考虑了文档长度归一化，短文档中的匹配权重更高

> **面试要点**：被问到"ES 如何计算搜索结果排名"时，回答 BM25 算法，并能说出 TF（词频）、IDF（逆文档频率）、文档长度归一化三个核心因素即可。

---

## 七、深度分页问题

### 7.1 from + size 的问题

ES 默认的分页方式：

```json
GET /my_index/_search
{
  "from": 10000,
  "size": 10
}
```

**问题分析**：

假设索引有 5 个主分片，查询 `from=10000, size=10`：

1. 协调节点向 5 个分片发起请求
2. **每个分片**返回 `10000 + 10 = 10010` 条结果（排序后的 DocId + Score）
3. 协调节点汇总 `5 × 10010 = 50050` 条结果
4. 全局排序后取第 10001 ~ 10010 条
5. 再去对应分片取回这 10 条的完整文档

**性能瓶颈**：
- 分页越深，每个分片需要返回的数据越多
- 协调节点的内存和排序压力越大
- ES 默认限制 `from + size ≤ 10000`（`index.max_result_window`）

### 7.2 解决方案

#### （1）Scroll API（快照遍历）

```json
// 第一次请求，创建快照
POST /my_index/_search?scroll=5m
{
  "size": 100,
  "query": { "match_all": {} }
}
// 返回 scroll_id

// 后续请求，使用 scroll_id 翻页
POST /_search/scroll
{
  "scroll": "5m",
  "scroll_id": "DXF1ZXJ5QW5kRmV0Y2gBA..."
}
```

- 原理：第一次查询时创建一个搜索上下文（快照），后续通过 scroll_id 依次获取下一批数据
- 优点：性能稳定，不受分页深度影响
- 缺点：
  - 占用服务端资源（维护快照上下文）
  - **不适合实时搜索**，快照创建后新写入的文档不可见
  - ES 7.x 开始标记为 deprecated，推荐使用 `search_after` 或 `point in time`

#### （2）Search After（实时深度翻页）

```json
// 第一页
GET /my_index/_search
{
  "size": 10,
  "sort": [
    { "created_at": "desc" },
    { "_id": "asc" }
  ]
}

// 后续页（使用上一页最后一条记录的排序值）
GET /my_index/_search
{
  "size": 10,
  "search_after": ["2024-01-01T00:00:00", "doc_abc"],
  "sort": [
    { "created_at": "desc" },
    { "_id": "asc" }
  ]
}
```

- 原理：基于上一页最后一条记录的排序值，每个分片只返回该排序值之后的 `size` 条记录
- 优点：性能好，不受分页深度影响，支持实时数据
- 缺点：只能逐页翻页（向前/向后），不能跳转到任意页

#### （3）方案对比

| 方案 | 适用场景 | 性能 | 实时性 | 是否支持跳页 | 备注 |
|------|---------|------|--------|------------|------|
| **from + size** | 浅分页（前几页） | 深分页时差 | 实时 | 支持 | 默认方式，`from + size ≤ 10000` |
| **scroll** | 大数据量导出、全量遍历 | 稳定 | 非实时（快照） | 不支持 | ES 7.x+ deprecated |
| **search_after** | 实时深度翻页（"下一页"） | 稳定 | 实时 | 不支持 | 推荐方案，需配合排序字段 |
| **PIT + search_after** | 实时深度翻页（一致性快照） | 稳定 | 准实时 | 不支持 | ES 7.10+ 推荐，Point in Time |

> **面试要点**：这是 ES 最高频的面试题之一。答题思路：先说明 from+size 的问题（协调节点需要汇总大量数据），再给出解决方案（scroll 适合导出、search_after 适合实时翻页），最后提一下 PIT + search_after 是最新推荐方案。

---

## 八、聚合分析

ES 的聚合分析类似于 SQL 的 `GROUP BY` + 聚合函数，但功能更强大，支持嵌套和管道。

### 8.1 三种聚合类型

#### （1）Bucket Aggregation（桶聚合）

类似 SQL 的 `GROUP BY`，将文档分到不同的桶中：

```json
GET /orders/_search
{
  "size": 0,
  "aggs": {
    "order_by_status": {
      "terms": {
        "field": "status.keyword",
        "size": 10
      }
    }
  }
}
```

常用桶聚合：

| 聚合类型 | 说明 | 类比 SQL |
|----------|------|---------|
| `terms` | 按字段值分组 | `GROUP BY field` |
| `range` | 按范围分组 | `CASE WHEN` |
| `date_histogram` | 按时间间隔分组 | `GROUP BY DATE_FORMAT(...)` |
| `histogram` | 按数值间隔分组 | 自定义区间 |
| `filter` / `filters` | 按条件过滤分组 | `WHERE` + `GROUP BY` |

#### （2）Metrics Aggregation（指标聚合）

类似 SQL 的 `COUNT / SUM / AVG / MAX / MIN`：

```json
GET /orders/_search
{
  "size": 0,
  "aggs": {
    "avg_amount": { "avg": { "field": "amount" } },
    "max_amount": { "max": { "field": "amount" } },
    "total_amount": { "sum": { "field": "amount" } },
    "amount_stats": { "stats": { "field": "amount" } }
  }
}
```

| 聚合类型 | 说明 |
|----------|------|
| `avg` | 平均值 |
| `sum` | 求和 |
| `max` / `min` | 最大/最小值 |
| `value_count` | 计数 |
| `stats` | 一次返回 count, min, max, avg, sum |
| `cardinality` | 去重计数（近似，基于 HyperLogLog++） |
| `percentiles` | 百分位数 |

#### （3）Pipeline Aggregation（管道聚合）

在其他聚合结果的基础上做二次聚合：

```json
GET /orders/_search
{
  "size": 0,
  "aggs": {
    "monthly_sales": {
      "date_histogram": {
        "field": "order_date",
        "calendar_interval": "month"
      },
      "aggs": {
        "total_sales": { "sum": { "field": "amount" } },
        "cumulative_sales": {
          "cumulative_sum": { "buckets_path": "total_sales" }
        }
      }
    }
  }
}
```

常用管道聚合：`cumulative_sum`（累计求和）、`derivative`（导数/环比）、`moving_avg`（移动平均）、`bucket_sort`（桶排序）。

### 8.2 典型使用场景

| 场景 | 聚合组合 |
|------|---------|
| 商品销量排行榜 | `terms`（按商品分组）+ `sum`（销量求和）+ `bucket_sort`（排序） |
| 每日订单趋势图 | `date_histogram`（按天分桶）+ `count` / `sum` |
| 用户画像分析 | 多层 `terms` 嵌套（地区 → 年龄段 → 消费等级） |
| 日志错误统计 | `terms`（按错误类型分组）+ `date_histogram`（按时间趋势） |
| 价格区间分布 | `range` 或 `histogram`（按价格区间分桶）+ `count` |

---

## 九、与 MySQL 数据同步

在典型架构中，MySQL 是数据主存储，ES 是搜索副本。核心问题是：**如何保持 MySQL 和 ES 的数据一致性？**

### 9.1 同步方案详解

#### （1）同步双写

```java
@Transactional
public void createOrder(Order order) {
    // 1. 写入 MySQL
    orderMapper.insert(order);
    // 2. 写入 ES
    esClient.index(order);
}
```

- 优点：实现简单，实时性最高
- 缺点：
  - 代码侵入性强，业务代码耦合 ES 逻辑
  - 无法保证原子性（MySQL 成功但 ES 失败怎么办？）
  - 影响业务接口响应时间（增加 ES 写入耗时）

#### （2）异步 MQ 同步（推荐）

```
业务服务 → MySQL（写入成功）
    ↓
发送消息到 MQ（如 Kafka / RocketMQ）
    ↓
ES 同步服务（消费消息，写入 ES）
```

- 优点：业务解耦，不影响主流程性能，MQ 保证消息可靠投递
- 缺点：引入 MQ 中间件，增加系统复杂度；有一定延迟（通常秒级）
- 注意：需要处理消息消费失败重试和幂等性

#### （3）Canal 监听 Binlog（推荐）

```
MySQL（binlog）  →  Canal（伪装 MySQL Slave）  →  ES 同步服务
```

- 原理：Canal 伪装为 MySQL 的从库（Slave），订阅 Master 的 binlog，解析数据变更事件，推送到下游
- 优点：
  - 完全不侵入业务代码（零代码改造）
  - 数据变更都能捕获（包括直接 SQL 修改的数据）
  - 可靠性高
- 缺点：
  - 需要部署和维护 Canal 服务
  - MySQL 需要开启 binlog（ROW 格式）
  - binlog 解析有一定延迟（通常秒级）

#### （4）Logstash 定时轮询

```
Logstash（定时 SQL 查询 MySQL）  →  ES
```

```ruby
# Logstash 配置示例
input {
  jdbc {
    jdbc_driver_library => "mysql-connector.jar"
    jdbc_connection_string => "jdbc:mysql://localhost:3306/mydb"
    statement => "SELECT * FROM orders WHERE update_time > :sql_last_value"
    schedule => "*/5 * * * *"    # 每 5 分钟执行一次
    use_column_value => true
    tracking_column => "update_time"
  }
}
output {
  elasticsearch {
    hosts => ["localhost:9200"]
    index => "orders"
    document_id => "%{id}"
  }
}
```

- 优点：配置简单，开箱即用，不需要编写代码
- 缺点：
  - 定时轮询，实时性差（分钟级延迟）
  - 对 MySQL 有查询压力
  - 无法感知物理删除（需要用逻辑删除 + 标记位）

### 9.2 方案对比表

| 方案 | 实时性 | 代码侵入 | 一致性保障 | 运维复杂度 | 适用场景 |
|------|--------|---------|-----------|-----------|---------|
| **同步双写** | 最高（ms 级） | 高 | 弱（非原子） | 低 | 小规模项目、简单场景 |
| **异步 MQ** | 高（秒级） | 中 | 中（消息可靠投递） | 中 | 大多数业务场景（推荐） |
| **Canal Binlog** | 高（秒级） | 无 | 高（基于 binlog） | 高 | 已有 Canal 基础设施或需要零侵入的场景（推荐） |
| **Logstash 轮询** | 低（分钟级） | 无 | 中 | 低 | 对实时性要求不高的场景（如报表数据同步） |

> **面试要点**：回答时先说最常用的两种方案（异步 MQ 和 Canal），然后分析优缺点。如果面试官追问一致性问题，可以提到最终一致性、消息重试、幂等写入等策略。

---

## 十、面试高频问题

### Q1：ES 的倒排索引是什么？和 MySQL 的 B+Tree 索引有什么区别？

**回答要点**：
- 倒排索引：从词项出发，映射到包含该词项的文档列表。适合全文搜索，通过关键词快速定位文档
- B+Tree 索引：从索引键出发，定位到数据行。适合精确查找、范围查询
- 区别：MySQL 的 `LIKE '%keyword%'` 无法命中索引，只能全表扫描；ES 通过倒排索引可以 O(1) 定位到包含关键词的文档
- 互补关系：MySQL 做业务主存储，ES 做搜索引擎

### Q2：ES 为什么是近实时的？能做到真正的实时吗？

**回答要点**：
- ES 写入文档后先存入 Index Buffer，默认每 1 秒 refresh 一次，将 Buffer 中的文档生成 Segment 后才可搜索
- 这 1 秒的间隔就是"近实时"的原因
- 可以手动调用 `_refresh` API 做到"准实时"，但频繁 refresh 影响写入性能
- 如果将 `refresh_interval` 设为 `"1ms"` 或每次写入后手动 refresh，几乎可以做到实时，但性能代价大
- 对于搜索场景，1 秒延迟通常可以接受

### Q3：ES 深度分页怎么解决？

**回答要点**：
- 问题：`from + size` 方式在深分页时，每个分片需要返回 `from + size` 条数据，协调节点需要汇总排序，内存和性能开销巨大
- 方案一：`scroll` API — 创建快照遍历全量数据，适合数据导出，不适合实时搜索（已 deprecated）
- 方案二：`search_after` — 基于上一页排序值的游标翻页，性能稳定，推荐用于实时翻页
- 方案三：`PIT + search_after` — ES 7.10+ 推荐，Point in Time 提供一致性快照
- 业务角度：限制用户最大翻页深度（如只允许翻前 100 页），引导用户使用搜索条件缩小范围

### Q4：ES 的写入流程是什么？Translog 的作用是什么？

**回答要点**：
- 客户端请求 → 协调节点路由 → 主分片写入（Index Buffer + Translog）→ 同步副本 → 返回确认
- 主分片内部：Buffer → Refresh → Segment（可搜索）→ Flush → 磁盘持久化
- Translog 类似 MySQL 的 redo log，在 Refresh 还没生成 Segment 或 Flush 还没写磁盘时，保证宕机后数据可恢复
- Translog 是追加写入，性能很高

### Q5：如何保证 MySQL 和 ES 的数据一致性？

**回答要点**：
- 推荐方案一：异步 MQ — 业务写 MySQL 后发消息到 MQ，独立消费者消费消息写 ES，通过 MQ 的可靠投递保证最终一致性
- 推荐方案二：Canal 监听 binlog — 零代码侵入，Canal 伪装 MySQL 从库实时同步数据变更到 ES
- 一致性保障：两种方案都是最终一致性，需要处理消费失败重试和幂等写入
- 不推荐同步双写：代码耦合、无法保证原子性、影响主流程性能

### Q6：ES 集群是如何保证高可用的？

**回答要点**：
- **数据冗余**：通过 Replica Shard（副本分片），主分片和副本分片分布在不同节点上
- **故障转移**：当持有主分片的节点宕机时，对应的副本分片会被提升为新的主分片
- **Master 选举**：通过 Master-eligible 节点投票选举新 Master（建议奇数个，至少 3 个）
- **脑裂防护**：ES 7.x+ 使用新的集群协调机制，自动避免脑裂（不再需要手动配置 `minimum_master_nodes`）
- **集群健康状态**：Green（所有分片已分配）、Yellow（主分片正常，部分副本未分配）、Red（部分主分片未分配）

### Q7：ES 中 text 和 keyword 类型有什么区别？

**回答要点**：
- `text` 类型：会经过分词器分析，建立倒排索引。适用于全文搜索场景（如商品标题、文章内容）
- `keyword` 类型：不分词，整个值作为一个 Term。适用于精确匹配、排序、聚合场景（如订单号、状态码、标签）
- 实际使用中，一个字段通常同时定义 `text` 和 `keyword` 子字段：

```json
{
  "title": {
    "type": "text",
    "analyzer": "ik_max_word",
    "fields": {
      "keyword": {
        "type": "keyword"
      }
    }
  }
}
```

- 搜索时用 `title`（全文检索），排序/聚合时用 `title.keyword`（精确值）

### Q8：ES 如何进行性能调优？

**回答要点**：
- **写入优化**：
  - 批量写入（Bulk API），减少网络开销
  - 增大 `refresh_interval`（如 30s），减少 Segment 生成频率
  - 批量导入时临时关闭副本分片（`number_of_replicas: 0`）
- **查询优化**：
  - 合理使用 filter 代替 query（filter 不计算评分，且可缓存）
  - 避免深度分页，使用 `search_after`
  - 避免使用 `wildcard` 前缀通配查询
  - 冷热架构：热数据放 SSD，冷数据放 HDD
- **集群优化**：
  - 合理设置分片数（单个分片建议 10~50GB）
  - 预留 50% 的磁盘空间给操作系统文件缓存
  - JVM 堆内存设置为物理内存的 50%，不超过 32GB（压缩指针上限）
  - 关闭不需要搜索的字段索引（`"index": false`）

---

## 附：核心知识点速查表

| 知识点 | 一句话总结 |
|--------|----------|
| 倒排索引 | 词项 → 文档 ID 列表，全文搜索的基石 |
| FST | Term Index 的数据结构，常驻内存，加速词项查找 |
| Segment | Lucene 最小索引单元，不可变，refresh 时生成 |
| Translog | 事务日志，保证宕机恢复，类似 MySQL redo log |
| Refresh | Buffer → Segment（内存），使文档可搜索，默认 1s |
| Flush | Segment → 磁盘 + 清空 Translog，默认 30min |
| NRT | 近实时，因为 1s 的 refresh 间隔导致写入到可搜索有延迟 |
| BM25 | 默认相关性评分算法，考虑 TF、IDF、文档长度归一化 |
| 分片路由 | `hash(routing) % primary_shards`，决定文档存在哪个分片 |
| search_after | 基于排序值的游标翻页，解决深度分页问题的推荐方案 |
| Canal | 伪装 MySQL 从库，解析 binlog 同步数据到 ES，零代码侵入 |

---

> **学习建议**：重点掌握倒排索引原理、写入流程（refresh / flush / translog）、深度分页方案、数据同步方案。这四个是 ES 相关面试的必问知识点。如果简历中提到了 ES 项目经验，还需要准备分词器选择、集群调优、聚合分析等进阶内容。
