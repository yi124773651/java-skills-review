# Elasticsearch 应用与调优

---

## 一、DSL 查询语法

### 1.1 查询分类

Elasticsearch 的查询 DSL（Domain Specific Language）基于 JSON 构建，主要分为以下几类：

#### 全文查询（Full-text Queries）

适用于 `text` 类型字段，查询前会对输入进行**分词处理**。

**match 查询**：最常用的全文查询，会对查询文本分词后进行匹配。

```json
GET /products/_search
{
  "query": {
    "match": {
      "title": "华为手机"
    }
  }
}
```

> 上述查询会将"华为手机"分词为"华为"和"手机"，匹配包含任一词的文档（默认 OR）。

**match_phrase 查询**：短语匹配，要求分词后的所有词项必须按顺序出现且位置相邻。

```json
GET /products/_search
{
  "query": {
    "match_phrase": {
      "title": "华为手机"
    }
  }
}
```

> 比 match 更严格，要求词项顺序和位置完全匹配，可通过 `slop` 参数允许一定间距。

**multi_match 查询**：在多个字段上执行 match 查询。

```json
GET /products/_search
{
  "query": {
    "multi_match": {
      "query": "华为手机",
      "fields": ["title", "description^2"]
    }
  }
}
```

> `^2` 表示 description 字段的权重是 title 的两倍，影响相关性得分。

#### 精确查询（Term-level Queries）

适用于 `keyword`、`数值`、`日期` 等结构化字段，**不会对查询文本分词**。

```json
// term 精确匹配单个值
GET /products/_search
{
  "query": {
    "term": {
      "status": { "value": "published" }
    }
  }
}

// terms 匹配多个值（类似 SQL 的 IN）
GET /products/_search
{
  "query": {
    "terms": {
      "status": ["published", "draft"]
    }
  }
}

// range 范围查询
GET /products/_search
{
  "query": {
    "range": {
      "price": { "gte": 100, "lte": 500 }
    }
  }
}

// exists 字段是否存在
GET /products/_search
{
  "query": {
    "exists": { "field": "description" }
  }
}
```

#### 复合查询（Compound Queries）

通过 `bool` 将多个查询条件组合在一起。

```json
GET /products/_search
{
  "query": {
    "bool": {
      "must": [...],
      "should": [...],
      "must_not": [...],
      "filter": [...]
    }
  }
}
```

---

### 1.2 match vs term 的核心区别

| 对比维度 | match | term |
|---------|-------|------|
| 是否分词 | 会对查询文本分词 | 不对查询文本分词 |
| 适用字段类型 | text | keyword、数值、日期 |
| 典型场景 | 全文搜索 | 精确匹配、过滤 |
| 是否计算得分 | 是（TF-IDF / BM25） | 是（但通常放在 filter 中） |

**常见踩坑**：用 `term` 查询 `text` 类型字段时，由于 text 字段的值已被分词存储（如"华为手机"被分词为"华为"和"手机"），用 `term` 查询原始值"华为手机"会匹配不到结果。

**最佳实践**：对需要精确匹配的字符串字段，使用 `keyword` 类型或者 multi-field 映射。

```json
"title": {
  "type": "text",
  "fields": {
    "keyword": { "type": "keyword" }
  }
}
```

- 全文搜索用 `title`（text 类型）
- 精确匹配/排序/聚合用 `title.keyword`（keyword 类型）

---

### 1.3 bool 查询详解

bool 查询是 ES 中最重要的复合查询，包含四个子句：

| 子句 | 作用 | 是否计算得分 | 是否可缓存 |
|------|------|------------|-----------|
| must | 必须匹配 | 是 | 否 |
| filter | 必须匹配（过滤） | 否 | 是 |
| should | 至少匹配一个（或提升得分） | 是 | 否 |
| must_not | 必须不匹配 | 否 | 是 |

**核心面试点**：`filter` 不参与评分，ES 可以缓存其结果，性能显著优于 `must`。在不需要相关性排序的场景下，应优先使用 `filter`。

**实际查询示例**：查询价格在 100-500 之间、品牌为"华为"、标题包含"手机"的已上架商品。

```json
GET /products/_search
{
  "query": {
    "bool": {
      "must": [
        { "match": { "title": "手机" } }
      ],
      "filter": [
        { "term": { "brand.keyword": "华为" } },
        { "range": { "price": { "gte": 100, "lte": 500 } } },
        { "term": { "status": "published" } }
      ],
      "must_not": [
        { "term": { "is_deleted": true } }
      ],
      "should": [
        { "term": { "is_hot": true } }
      ]
    }
  }
}
```

> 此查询中，title 的 match 决定相关性得分，filter 中的条件仅做过滤且会被缓存，should 用于加分（is_hot 商品排名更靠前）。

---

### 1.4 高亮查询

高亮查询在搜索结果中对匹配关键词添加标签，常用于前端搜索结果展示。

```json
GET /products/_search
{
  "query": {
    "match": { "title": "华为手机" }
  },
  "highlight": {
    "pre_tags": ["<em class='highlight'>"],
    "post_tags": ["</em>"],
    "fields": {
      "title": {},
      "description": {
        "fragment_size": 150,
        "number_of_fragments": 3
      }
    }
  }
}
```

返回结果中 `highlight` 字段示例：

```json
"highlight": {
  "title": ["<em class='highlight'>华为</em><em class='highlight'>手机</em> Mate60 Pro"]
}
```

**高亮器类型**：
- `unified`（默认，推荐）：基于 BM25，适用于大多数场景
- `plain`：标准高亮器，对大文本性能较差
- `fvh`（Fast Vector Highlighter）：需要开启 `term_vector`，适用于大文本字段

---

## 二、聚合分析实战

ES 聚合（Aggregation）类似于 SQL 的 `GROUP BY` + 聚合函数，是数据分析的核心能力。

### 2.1 桶聚合（Bucket Aggregation）

桶聚合按照某种规则将文档分组到不同的"桶"中。

#### terms 聚合 —— 分组统计

```json
GET /products/_search
{
  "size": 0,
  "aggs": {
    "brand_distribution": {
      "terms": {
        "field": "brand.keyword",
        "size": 20,
        "order": { "_count": "desc" }
      }
    }
  }
}
```

> `size: 0` 表示不返回文档，只返回聚合结果。类似 SQL：`SELECT brand, COUNT(*) FROM products GROUP BY brand ORDER BY COUNT(*) DESC LIMIT 20`

#### date_histogram 聚合 —— 按日期分组

```json
GET /orders/_search
{
  "size": 0,
  "aggs": {
    "daily_orders": {
      "date_histogram": {
        "field": "create_time",
        "calendar_interval": "day",
        "format": "yyyy-MM-dd",
        "min_doc_count": 0,
        "extended_bounds": {
          "min": "2025-01-01",
          "max": "2025-01-31"
        }
      }
    }
  }
}
```

> `min_doc_count: 0` 确保没有数据的日期也会返回空桶，`extended_bounds` 指定日期范围。

#### range 聚合 —— 范围分组

```json
GET /products/_search
{
  "size": 0,
  "aggs": {
    "price_ranges": {
      "range": {
        "field": "price",
        "ranges": [
          { "key": "低价", "to": 100 },
          { "key": "中价", "from": 100, "to": 500 },
          { "key": "高价", "from": 500 }
        ]
      }
    }
  }
}
```

---

### 2.2 指标聚合（Metrics Aggregation）

指标聚合对一组文档计算统计值。

```json
GET /products/_search
{
  "size": 0,
  "aggs": {
    "avg_price": { "avg": { "field": "price" } },
    "max_price": { "max": { "field": "price" } },
    "min_price": { "min": { "field": "price" } },
    "total_sales": { "sum": { "field": "sales_count" } },
    "brand_count": { "cardinality": { "field": "brand.keyword" } },
    "doc_count": { "value_count": { "field": "price" } }
  }
}
```

| 聚合类型 | 作用 | SQL 等价 |
|---------|------|---------|
| avg | 平均值 | AVG() |
| sum | 求和 | SUM() |
| max | 最大值 | MAX() |
| min | 最小值 | MIN() |
| cardinality | 去重计数（近似值） | COUNT(DISTINCT) |
| value_count | 计数 | COUNT() |

> `cardinality` 使用 HyperLogLog++ 算法，结果是近似值，存在极小误差，可通过 `precision_threshold` 控制精度。

---

### 2.3 嵌套聚合

桶聚合内部可以嵌套其他聚合，实现多层次的分析。

```json
GET /products/_search
{
  "size": 0,
  "aggs": {
    "by_brand": {
      "terms": { "field": "brand.keyword", "size": 10 },
      "aggs": {
        "avg_price": { "avg": { "field": "price" } },
        "by_category": {
          "terms": { "field": "category.keyword", "size": 5 },
          "aggs": {
            "avg_price": { "avg": { "field": "price" } }
          }
        }
      }
    }
  }
}
```

> 先按品牌分桶，计算每个品牌的平均价格；再在每个品牌桶内按分类分桶，计算各分类的平均价格。

---

### 2.4 典型聚合场景

#### 场景一：商品按分类聚合 + 平均价格

```json
GET /products/_search
{
  "size": 0,
  "query": {
    "term": { "status": "published" }
  },
  "aggs": {
    "category_stats": {
      "terms": { "field": "category.keyword", "size": 50 },
      "aggs": {
        "avg_price": { "avg": { "field": "price" } },
        "max_price": { "max": { "field": "price" } },
        "total_sales": { "sum": { "field": "sales_count" } }
      }
    }
  }
}
```

#### 场景二：日志按时间分组 + 错误率统计

```json
GET /app-logs/_search
{
  "size": 0,
  "aggs": {
    "per_hour": {
      "date_histogram": {
        "field": "@timestamp",
        "calendar_interval": "hour"
      },
      "aggs": {
        "total": { "value_count": { "field": "level.keyword" } },
        "error_count": {
          "filter": { "term": { "level.keyword": "ERROR" } },
          "aggs": {
            "count": { "value_count": { "field": "level.keyword" } }
          }
        }
      }
    }
  }
}
```

> 通过 `filter` 聚合在桶内筛选 ERROR 级别日志，实现每小时错误率的统计。

---

## 三、索引设计最佳实践

### 3.1 Mapping 设计

Mapping 定义了索引中字段的类型和处理方式，是索引设计的核心。

#### 字段类型选择

| 数据场景 | 推荐类型 | 说明 |
|---------|---------|------|
| 全文搜索 | text | 会分词，支持全文检索 |
| 精确匹配/排序/聚合 | keyword | 不分词，整体存储 |
| 整数（范围小） | integer | 4 字节 |
| 整数（范围大，如主键ID） | long | 8 字节 |
| 小数（精度要求不高） | float / double | 浮点数 |
| 小数（精度要求高，如金额） | scaled_float | 配合 scaling_factor 使用 |
| 日期 | date | 支持多种格式 |
| 布尔值 | boolean | true / false |
| 嵌套对象 | nested | 独立索引，支持嵌套查询 |
| IP 地址 | ip | 支持 CIDR 范围查询 |

#### 动态映射 vs 显式映射

```json
// 显式映射（生产推荐）
PUT /products
{
  "mappings": {
    "dynamic": "strict",
    "properties": {
      "title": {
        "type": "text",
        "analyzer": "ik_max_word",
        "search_analyzer": "ik_smart",
        "fields": {
          "keyword": { "type": "keyword", "ignore_above": 256 }
        }
      },
      "brand": { "type": "keyword" },
      "price": { "type": "scaled_float", "scaling_factor": 100 },
      "create_time": { "type": "date", "format": "yyyy-MM-dd HH:mm:ss||epoch_millis" },
      "description": {
        "type": "text",
        "analyzer": "ik_max_word",
        "index": true
      },
      "internal_code": {
        "type": "keyword",
        "index": false,
        "doc_values": false
      }
    }
  }
}
```

**关键设计原则**：

- **`dynamic: "strict"`**：禁止自动添加新字段，避免 Mapping 膨胀
- **multi-field（text + keyword）**：同一字段既能全文搜索也能精确匹配
- **`index: false`**：不需要搜索的字段禁用索引，节省空间
- **`doc_values: false`**：不需要排序/聚合的 text 字段禁用 doc_values
- **`ignore_above: 256`**：keyword 字段超过指定长度的值不索引

---

### 3.2 分片规划

分片是 ES 分布式存储和检索的基本单元，设计不当会严重影响性能。

**分片数计算公式**：

```
主分片数 = 预估数据量 / 单分片建议大小（30~50GB）
```

**核心原则**：

| 原则 | 说明 |
|------|------|
| 单分片大小 30~50GB | 过大影响恢复速度，过小浪费资源 |
| 分片数不超过节点数 × 3 | 避免热点和资源浪费 |
| 副本数根据可用性需求 | 通常 1 个副本即可，写入密集时可临时设为 0 |
| 避免过多小分片 | 每个分片消耗内存和文件句柄，过多分片导致集群压力大 |

**示例**：100GB 数据，3 个数据节点

```
主分片数 = 100GB / 40GB ≈ 3 个主分片
副本数 = 1（每个主分片 1 个副本）
总分片数 = 3 × (1 + 1) = 6 个分片
每个节点承载 = 6 / 3 = 2 个分片
```

---

### 3.3 索引模板（Index Template）

索引模板用于自动为匹配规则的新索引应用 settings 和 mappings。

```json
PUT _index_template/logs_template
{
  "index_patterns": ["app-logs-*"],
  "priority": 100,
  "template": {
    "settings": {
      "number_of_shards": 3,
      "number_of_replicas": 1,
      "refresh_interval": "5s",
      "analysis": {
        "analyzer": {
          "log_analyzer": {
            "type": "pattern",
            "pattern": "\\W+"
          }
        }
      }
    },
    "mappings": {
      "dynamic": "strict",
      "properties": {
        "@timestamp": { "type": "date" },
        "level": { "type": "keyword" },
        "message": { "type": "text", "analyzer": "log_analyzer" },
        "service": { "type": "keyword" },
        "trace_id": { "type": "keyword" }
      }
    }
  }
}
```

> 当创建名为 `app-logs-2025.01.15` 的索引时，会自动应用上述模板配置。

---

### 3.4 索引生命周期管理（ILM）

ILM 自动管理索引在不同阶段的行为，适合日志类时序数据。

```
Hot（热阶段）→ Warm（温阶段）→ Cold（冷阶段）→ Delete（删除阶段）
```

```json
PUT _ilm/policy/logs_policy
{
  "policy": {
    "phases": {
      "hot": {
        "min_age": "0ms",
        "actions": {
          "rollover": {
            "max_age": "1d",
            "max_primary_shard_size": "50gb"
          },
          "set_priority": { "priority": 100 }
        }
      },
      "warm": {
        "min_age": "7d",
        "actions": {
          "shrink": { "number_of_shards": 1 },
          "forcemerge": { "max_num_segments": 1 },
          "set_priority": { "priority": 50 },
          "allocate": {
            "require": { "data_tier": "warm" }
          }
        }
      },
      "cold": {
        "min_age": "30d",
        "actions": {
          "set_priority": { "priority": 0 },
          "allocate": {
            "require": { "data_tier": "cold" }
          }
        }
      },
      "delete": {
        "min_age": "90d",
        "actions": {
          "delete": {}
        }
      }
    }
  }
}
```

| 阶段 | 触发条件 | 动作 | 存储介质 |
|------|---------|------|---------|
| Hot | 新写入数据 | rollover（按时间/大小滚动） | SSD |
| Warm | 7 天后 | shrink（缩减分片）、forcemerge（合并段） | SSD/HDD |
| Cold | 30 天后 | 迁移到冷节点 | HDD |
| Delete | 90 天后 | 自动删除索引 | - |

---

## 四、性能调优

### 4.1 写入优化

#### 批量写入（Bulk API）

```json
POST /_bulk
{"index": {"_index": "products", "_id": "1"}}
{"title": "华为手机", "price": 4999}
{"index": {"_index": "products", "_id": "2"}}
{"title": "小米手机", "price": 2999}
{"update": {"_index": "products", "_id": "3"}}
{"doc": {"price": 1999}}
{"delete": {"_index": "products", "_id": "4"}}
```

**Bulk 最佳实践**：

- 单次 Bulk 大小建议 5~15MB，不超过 100MB
- 单次文档数建议 1000~5000 条
- 通过基准测试找到当前集群的最优批次大小

#### 调大 refresh_interval

```json
// 写入密集期间，暂时关闭自动刷新
PUT /products/_settings
{
  "index": { "refresh_interval": "-1" }
}

// 写入完成后恢复（默认 1s）
PUT /products/_settings
{
  "index": { "refresh_interval": "1s" }
}
```

> ES 默认每 1 秒执行一次 refresh，将内存缓冲区的数据写入 Segment 使其可被搜索。频繁 refresh 消耗大量 I/O，写入密集时可暂时关闭。

#### 关闭副本先写入再开启

```json
// 大批量导入前关闭副本
PUT /products/_settings
{
  "index": { "number_of_replicas": 0 }
}

// 导入完成后开启副本
PUT /products/_settings
{
  "index": { "number_of_replicas": 1 }
}
```

> 副本分片在主分片写入时需要同步数据，关闭副本可将写入吞吐量提升近一倍。

#### Translog flush 策略

```json
PUT /products/_settings
{
  "index": {
    "translog": {
      "durability": "async",
      "sync_interval": "30s",
      "flush_threshold_size": "1gb"
    }
  }
}
```

> `async` 模式下 translog 异步刷盘，降低每次写操作的延迟，但可能在宕机时丢失少量数据。生产环境需权衡数据安全性与写入性能。

#### 段合并优化

```json
PUT /products/_settings
{
  "index": {
    "merge": {
      "scheduler": {
        "max_thread_count": 1
      }
    }
  }
}
```

> 机械磁盘建议将合并线程数设为 1，SSD 可适当调大。大量写入后可手动触发 `POST /products/_forcemerge?max_num_segments=1`。

---

### 4.2 查询优化

#### 使用 filter 替代 query

```json
// 不推荐：所有条件都在 must 中，全部计算得分
{
  "query": {
    "bool": {
      "must": [
        { "match": { "title": "手机" } },
        { "term": { "status": "published" } },
        { "range": { "price": { "gte": 100 } } }
      ]
    }
  }
}

// 推荐：精确条件放 filter 中，利用缓存
{
  "query": {
    "bool": {
      "must": [
        { "match": { "title": "手机" } }
      ],
      "filter": [
        { "term": { "status": "published" } },
        { "range": { "price": { "gte": 100 } } }
      ]
    }
  }
}
```

#### 避免深分页（用 search_after）

```json
// 不推荐：深分页（from + size），ES 需要在每个分片上取 from + size 条数据再汇总排序
GET /products/_search
{
  "from": 10000,
  "size": 10,
  "query": { "match_all": {} }
}

// 推荐：search_after（基于上一页最后一条的排序值）
GET /products/_search
{
  "size": 10,
  "query": { "match_all": {} },
  "sort": [
    { "create_time": "desc" },
    { "_id": "asc" }
  ],
  "search_after": ["2025-01-15T10:30:00", "product_12345"]
}
```

> `from + size` 的问题：查第 10000 页时，每个分片需返回 10000 + 10 条数据给协调节点，内存和网络开销巨大。`search_after` 利用上一页的排序值做游标，性能恒定。

**三种分页方式对比**：

| 方式 | 适用场景 | 深分页 | 实时性 |
|------|---------|-------|--------|
| from + size | 随机跳页（前几页） | 不支持 | 实时 |
| search_after | 逐页翻页 | 支持 | 实时 |
| scroll | 全量导出 | 支持 | 快照（非实时） |

#### 避免 wildcard 前缀查询

```json
// 不推荐：前缀通配符，无法利用倒排索引，全量扫描
{ "wildcard": { "title.keyword": "*手机*" } }

// 推荐：使用 match 或 ngram 分词器替代
{ "match": { "title": "手机" } }
```

#### 使用 routing 减少分片扫描

```json
// 写入时指定 routing
PUT /orders/_doc/order_001?routing=user_123
{
  "user_id": "user_123",
  "amount": 99.9
}

// 查询时指定 routing，只查询特定分片
GET /orders/_search?routing=user_123
{
  "query": {
    "term": { "user_id": "user_123" }
  }
}
```

> 默认情况下，ES 将查询广播到所有分片。使用 routing 后，查询只命中特定分片，减少 N-1 个分片的无效扫描。

#### Profile API 分析慢查询

```json
GET /products/_search
{
  "profile": true,
  "query": {
    "bool": {
      "must": [{ "match": { "title": "手机" } }],
      "filter": [{ "range": { "price": { "gte": 100 } } }]
    }
  }
}
```

> 返回结果中包含每个查询阶段的耗时详情，用于定位性能瓶颈。也可使用 `_nodes/hot_threads` 排查 CPU 热点。

---

### 4.3 JVM 调优

#### 堆内存设置

```bash
# jvm.options 配置
-Xms16g
-Xmx16g
```

**核心原则**：

| 规则 | 说明 |
|------|------|
| Xms = Xmx | 避免堆内存动态扩缩引起 GC 抖动 |
| 不超过物理内存的 50% | 另一半留给 Lucene 文件系统缓存 |
| 不超过 32GB | 超过 32GB 后 JVM 无法使用压缩指针（Compressed OOPs），实际可用内存反而减少 |
| 建议值 | 26~31GB 之间（具体看 JVM 版本的压缩指针阈值） |

> **压缩指针（Compressed OOPs）**：JVM 在堆内存 <= 32GB 时使用 4 字节指针代替 8 字节指针，节省约 40% 的内存开销。超过 32GB 后指针膨胀为 8 字节，32GB 堆可能不如 31GB 堆的有效容量大。

#### GC 选择

```bash
# ES 8.x 默认使用 G1GC
-XX:+UseG1GC
-XX:G1HeapRegionSize=16m
-XX:InitiatingHeapOccupancyPercent=45
```

> G1GC 在大堆内存下表现优于 CMS，停顿时间更可控。不建议手动调优 GC 参数，除非有明确的 GC 日志分析依据。

---

### 4.4 集群调优

#### 角色分离

```yaml
# 专用 Master 节点（3 个，不存数据）
node.roles: [master]

# 专用 Data 节点（按需扩展）
node.roles: [data_hot]  # 或 data_warm, data_cold

# 专用协调节点（负责请求路由和结果汇总）
node.roles: []
```

| 角色 | 职责 | 配置建议 |
|------|------|---------|
| Master | 集群管理、元数据维护 | 3 个专用节点，低配即可（4C8G） |
| Data Hot | 存储热数据，负责读写 | 高配（SSD + 大内存 + 多核） |
| Data Warm/Cold | 存储历史数据 | 中低配（HDD + 中等内存） |
| Coordinating | 请求路由、结果合并 | 中配（大内存，用于聚合计算） |

#### 冷热架构

```yaml
# Hot 节点（SSD）
node.roles: [data_hot]
node.attr.data_tier: hot

# Warm 节点（SSD 或 HDD）
node.roles: [data_warm]
node.attr.data_tier: warm

# Cold 节点（HDD）
node.roles: [data_cold]
node.attr.data_tier: cold
```

> 配合 ILM 策略，新数据写入 Hot 节点（SSD），过期后自动迁移到 Warm/Cold 节点（HDD），实现存储成本与查询性能的平衡。

#### 跨机架感知

```yaml
# elasticsearch.yml
node.attr.rack: rack_1

# 集群级别配置
cluster.routing.allocation.awareness.attributes: rack
cluster.routing.allocation.awareness.force.rack.values: rack_1,rack_2
```

> 确保主分片和副本分片分布在不同机架上，当一个机架故障时数据仍然可用。`force` 配置防止所有分片分配到同一机架。

---

## 五、Java 客户端

### 5.1 客户端演进

| 客户端 | 版本 | 状态 | 说明 |
|-------|------|------|------|
| TransportClient | 2.x ~ 7.x | 已废弃 | 基于 TCP 9300 端口，直连节点 |
| RestHighLevelClient | 6.x ~ 7.x | 已废弃（7.15 开始） | 基于 HTTP REST，封装较好 |
| Elasticsearch Java Client | 7.15+ / 8.x | **推荐** | 全新 fluent API，支持泛型 |
| Spring Data Elasticsearch | - | 推荐 | Spring 生态集成，基于上述客户端 |

### 5.2 Spring Data Elasticsearch 使用

#### 实体定义

```java
@Document(indexName = "products")
@Setting(shards = 3, replicas = 1)
public class Product {

    @Id
    private String id;

    @Field(type = FieldType.Text, analyzer = "ik_max_word", searchAnalyzer = "ik_smart")
    private String title;

    @Field(type = FieldType.Keyword)
    private String brand;

    @Field(type = FieldType.Double)
    private Double price;

    @Field(type = FieldType.Date, format = DateFormat.date_hour_minute_second)
    private LocalDateTime createTime;

    @Field(type = FieldType.Keyword)
    private String status;

    // getter / setter 省略
}
```

#### Repository 方式

```java
public interface ProductRepository extends ElasticsearchRepository<Product, String> {

    // 方法名派生查询
    List<Product> findByBrandAndStatus(String brand, String status);

    List<Product> findByPriceBetween(Double minPrice, Double maxPrice);

    // 自定义查询
    @Query("{\"bool\": {\"must\": [{\"match\": {\"title\": \"?0\"}}], \"filter\": [{\"term\": {\"status\": \"?1\"}}]}}")
    Page<Product> searchByTitleAndStatus(String title, String status, Pageable pageable);
}
```

#### ElasticsearchOperations 方式

```java
@Service
public class ProductSearchService {

    @Autowired
    private ElasticsearchOperations elasticsearchOperations;

    public SearchHits<Product> search(String keyword, String brand, Double minPrice, Double maxPrice) {
        BoolQueryBuilder boolQuery = QueryBuilders.boolQuery();

        // 全文搜索放 must
        if (StringUtils.hasText(keyword)) {
            boolQuery.must(QueryBuilders.matchQuery("title", keyword));
        }

        // 精确过滤放 filter
        if (StringUtils.hasText(brand)) {
            boolQuery.filter(QueryBuilders.termQuery("brand", brand));
        }
        if (minPrice != null && maxPrice != null) {
            boolQuery.filter(QueryBuilders.rangeQuery("price").gte(minPrice).lte(maxPrice));
        }

        NativeSearchQuery query = new NativeSearchQueryBuilder()
                .withQuery(boolQuery)
                .withHighlightBuilder(new HighlightBuilder()
                        .field("title")
                        .preTags("<em>")
                        .postTags("</em>"))
                .withPageable(PageRequest.of(0, 20))
                .withSort(SortBuilders.fieldSort("price").order(SortOrder.ASC))
                .build();

        return elasticsearchOperations.search(query, Product.class);
    }
}
```

---

### 5.3 批量操作

```java
@Service
public class ProductBulkService {

    @Autowired
    private ElasticsearchOperations elasticsearchOperations;

    /**
     * 批量写入商品数据
     */
    public void bulkIndex(List<Product> products) {
        List<IndexQuery> queries = products.stream()
                .map(product -> new IndexQueryBuilder()
                        .withId(product.getId())
                        .withObject(product)
                        .build())
                .collect(Collectors.toList());

        // 分批执行，每批 1000 条
        List<List<IndexQuery>> batches = Lists.partition(queries, 1000);
        for (List<IndexQuery> batch : batches) {
            elasticsearchOperations.bulkIndex(batch, IndexCoordinates.of("products"));
        }
    }

    /**
     * 批量更新
     */
    public void bulkUpdate(List<Product> products) {
        List<UpdateQuery> updates = products.stream()
                .map(product -> UpdateQuery.builder(product.getId())
                        .withDocument(Document.from(objectMapper.convertValue(product, Map.class)))
                        .withDocAsUpsert(true)
                        .build())
                .collect(Collectors.toList());

        elasticsearchOperations.bulkUpdate(updates, IndexCoordinates.of("products"));
    }
}
```

---

## 六、与 MySQL 数据同步方案详解

### 6.1 Canal + MQ + ES 架构

这是生产环境中最主流的 MySQL 到 ES 数据同步方案。

**架构流程**：

```
MySQL (binlog) → Canal Server → MQ (Kafka/RocketMQ) → Consumer → Elasticsearch
```

**详细流程说明**：

1. **Canal 伪装为 MySQL Slave**：Canal Server 连接 MySQL，注册为 Slave 节点，实时接收 binlog 事件
2. **解析 binlog**：Canal 将 binlog 解析为结构化的数据变更事件（INSERT / UPDATE / DELETE）
3. **发送到 MQ**：Canal 将变更事件发送到 Kafka 或 RocketMQ，以表名为 Topic
4. **消费者消费并写入 ES**：下游消费者从 MQ 读取消息，转换为 ES 文档并写入

```
┌─────────┐     binlog      ┌──────────┐    消息     ┌──────────────┐
│  MySQL  │ ──────────────→ │  Canal   │ ────────→  │ Kafka/RMQ    │
│ (主库)   │                 │  Server  │            │              │
└─────────┘                 └──────────┘            └──────┬───────┘
                                                          │
                                                     消费消息
                                                          │
                                                          ▼
                                                   ┌──────────────┐
                                                   │  ES Consumer │
                                                   │  (Java 应用)  │
                                                   └──────┬───────┘
                                                          │
                                                      Bulk 写入
                                                          │
                                                          ▼
                                                   ┌──────────────┐
                                                   │Elasticsearch │
                                                   │   Cluster    │
                                                   └──────────────┘
```

**Consumer 端核心代码示例**：

```java
@Component
@RocketMQMessageListener(topic = "canal_product_topic", consumerGroup = "es_sync_group")
public class ProductSyncConsumer implements RocketMQListener<CanalMessage> {

    @Autowired
    private ElasticsearchOperations esOps;

    @Override
    public void onMessage(CanalMessage message) {
        String type = message.getType(); // INSERT / UPDATE / DELETE
        List<Map<String, Object>> data = message.getData();

        switch (type) {
            case "INSERT":
            case "UPDATE":
                List<IndexQuery> queries = data.stream()
                        .map(row -> new IndexQueryBuilder()
                                .withId(String.valueOf(row.get("id")))
                                .withObject(convertToProduct(row))
                                .build())
                        .collect(Collectors.toList());
                esOps.bulkIndex(queries, IndexCoordinates.of("products"));
                break;
            case "DELETE":
                data.forEach(row ->
                    esOps.delete(String.valueOf(row.get("id")), IndexCoordinates.of("products"))
                );
                break;
        }
    }
}
```

**方案优势**：
- 对业务代码零侵入，不需要修改现有 CRUD 逻辑
- MQ 解耦，削峰填谷，消费端可独立扩容
- 支持多个消费者订阅同一 binlog 变更

---

### 6.2 数据一致性保证

#### 消费幂等

由于 MQ 可能重复投递消息，消费端必须保证幂等性。

```java
// 方案一：利用 ES 的 _id 天然幂等（相同 _id 的 index 操作会覆盖）
// 将 MySQL 主键作为 ES 文档 _id，重复写入不会产生重复数据

// 方案二：维护消费位点表（适用于需要严格幂等的场景）
@Transactional
public void consume(CanalMessage message) {
    String messageId = message.getId();
    // 幂等校验
    if (consumeRecordMapper.existsById(messageId)) {
        log.warn("重复消息，跳过: {}", messageId);
        return;
    }
    // 执行同步逻辑
    syncToES(message);
    // 记录消费位点
    consumeRecordMapper.insert(new ConsumeRecord(messageId));
}
```

#### 延迟问题处理

- **正常延迟**：Canal + MQ 链路延迟通常在毫秒到秒级，加上 ES 的 refresh_interval（默认 1s），总延迟约 1~3 秒
- **写入后立即查询**：对于"写入 MySQL 后立即搜索"的场景，可以在写入 MySQL 后同步双写 ES，或在查询时同时查 MySQL 兜底
- **MQ 积压处理**：监控消费延迟，出现积压时增加消费者实例并行消费

#### 数据校验与修复

```java
/**
 * 定时全量校验任务（每天凌晨执行）
 */
@Scheduled(cron = "0 0 2 * * ?")
public void dataConsistencyCheck() {
    // 1. 从 MySQL 查询所有数据的 id 和 update_time
    List<ProductCheckDTO> mysqlData = productMapper.selectIdAndUpdateTime();

    // 2. 从 ES 查询对应数据
    // 3. 对比差异：缺失、多余、数据不一致
    // 4. 将差异数据重新同步到 ES
    List<Long> inconsistentIds = findInconsistentIds(mysqlData);

    if (!inconsistentIds.isEmpty()) {
        log.warn("发现 {} 条不一致数据，开始修复", inconsistentIds.size());
        repairData(inconsistentIds);
    }
}
```

**数据一致性保障总结**：

| 策略 | 说明 |
|------|------|
| 消费幂等 | 利用 ES _id 覆盖写入 + 消费位点去重 |
| 失败重试 | MQ 消费失败进入重试队列，多次失败进入死信队列人工处理 |
| 定时校验 | 每天全量/增量比对 MySQL 和 ES 数据 |
| 告警监控 | 监控消费延迟、ES 写入失败率、数据不一致数量 |

---

## 七、常见问题排查

### 集群状态 Red / Yellow 排查

```bash
# 查看集群健康状态
GET _cluster/health

# 查看各索引状态
GET _cluster/health?level=indices

# 查看未分配的分片
GET _cat/shards?v&h=index,shard,primar,state,unassigned.reason&s=state
```

| 状态 | 含义 | 常见原因 |
|------|------|---------|
| Green | 所有主分片和副本分片正常 | 正常状态 |
| Yellow | 主分片正常，部分副本分片未分配 | 单节点集群、节点数少于副本数+1 |
| Red | 部分主分片未分配 | 节点宕机、磁盘满、分片损坏 |

### 分片未分配排查

```bash
# 查看未分配原因
GET _cluster/allocation/explain
{
  "index": "products",
  "shard": 0,
  "primary": true
}
```

**常见未分配原因**：
- `NODE_LEFT`：节点离开集群
- `ALLOCATION_FAILED`：分配失败（如磁盘空间不足）
- `CLUSTER_RECOVERED`：集群恢复中
- `INDEX_CREATED`：索引刚创建但分配规则不满足

### 慢查询日志分析

```json
PUT /products/_settings
{
  "index.search.slowlog.threshold.query.warn": "5s",
  "index.search.slowlog.threshold.query.info": "2s",
  "index.search.slowlog.threshold.fetch.warn": "1s",
  "index.indexing.slowlog.threshold.index.warn": "10s"
}
```

> 慢查询日志记录在 ES 日志目录中，包含完整的查询 DSL，方便分析和优化。

### 磁盘水位线告警

```json
// 查看磁盘水位线配置
GET _cluster/settings?include_defaults&filter_path=*.cluster.routing.allocation.disk

// 调整水位线（紧急情况）
PUT _cluster/settings
{
  "persistent": {
    "cluster.routing.allocation.disk.watermark.low": "85%",
    "cluster.routing.allocation.disk.watermark.high": "90%",
    "cluster.routing.allocation.disk.watermark.flood_stage": "95%"
  }
}
```

| 水位线 | 默认值 | 触发行为 |
|-------|-------|---------|
| Low | 85% | 不再分配新分片到该节点 |
| High | 90% | 开始将分片迁移到其他节点 |
| Flood Stage | 95% | 索引设为只读（index.blocks.read_only_allow_delete） |

> 触发 Flood Stage 后，需要先清理磁盘空间，再手动解除只读状态：`PUT /products/_settings {"index.blocks.read_only_allow_delete": null}`

---

## 八、面试高频问题

### Q1：ES 的倒排索引原理是什么？

**答**：倒排索引是 ES 全文检索的核心数据结构。它将文档中的每个词项（Term）映射到包含该词项的文档列表（Posting List）。写入文档时，ES 对 text 字段进行分词，为每个词项建立倒排条目。查询时通过词项直接定位到文档列表，避免全表扫描。倒排索引由 Term Dictionary（词项字典）和 Posting List（倒排列表）组成，Term Dictionary 使用 FST（Finite State Transducer）压缩存储，Posting List 使用 Frame of Reference 和 Roaring Bitmap 压缩。

---

### Q2：ES 写入数据的流程是什么？

**答**：
1. 客户端发送写请求到协调节点（Coordinating Node）
2. 协调节点根据 routing 计算目标分片：`shard = hash(routing) % number_of_primary_shards`
3. 请求转发到主分片所在节点
4. 主分片写入数据到内存 Buffer，同时记录到 Translog（事务日志）
5. 每隔 refresh_interval（默认 1s），Buffer 中的数据写入新的 Segment，数据变为可搜索
6. 主分片写入成功后，并行转发到所有副本分片
7. 所有副本确认后，协调节点返回成功响应给客户端
8. 每隔一段时间（或 Translog 达到阈值），执行 Flush 操作，将内存中的 Segment 持久化到磁盘并清空 Translog

---

### Q3：为什么 ES 的 filter 查询比 must 快？

**答**：filter 查询不计算相关性得分（跳过评分步骤），ES 可以对 filter 的结果进行位图缓存（Bitset Cache）。当相同的 filter 条件再次出现时，直接从缓存获取结果，避免重复计算。此外，filter 上下文允许 ES 使用更高效的执行策略，如跳过评分相关的 TF-IDF / BM25 计算。在实际业务中，精确过滤条件（状态、分类、价格范围）占查询的大部分，放在 filter 中可显著提升性能。

---

### Q4：ES 如何解决深分页问题？

**答**：ES 的 `from + size` 分页方式在深分页时性能极差，因为每个分片需要返回 `from + size` 条数据到协调节点做全局排序。解决方案有两种：
- **search_after**：基于上一页最后一条记录的排序值做游标翻页，性能恒定，适合逐页浏览
- **scroll API**：创建数据快照，适合全量数据导出，但不适合实时查询（已建议用 PIT + search_after 替代）

ES 默认限制 `from + size <= 10000`（通过 `index.max_result_window` 配置），超过此值会报错。

---

### Q5：ES 集群的脑裂问题如何避免？

**答**：脑裂是指集群中出现两个 Master 节点，导致数据不一致。ES 7.x 之后已大幅改善：
- ES 7.x 引入了基于 quorum 的自动选主机制，不再需要手动配置 `discovery.zen.minimum_master_nodes`
- 推荐部署 3 个专用 Master 节点，保证 quorum 为 2
- 配置 `cluster.initial_master_nodes` 仅在首次启动时使用
- 确保 Master 节点之间网络稳定，避免网络分区

---

### Q6：如何选择 MySQL 到 ES 的数据同步方案？

**答**：主要方案对比如下：

| 方案 | 实时性 | 侵入性 | 复杂度 | 适用场景 |
|------|-------|-------|-------|---------|
| 同步双写 | 最高 | 高（改业务代码） | 低 | 简单场景、数据量小 |
| 异步 MQ | 较高（秒级） | 中（业务发消息） | 中 | 中等规模 |
| Canal + MQ | 较高（秒级） | 零侵入 | 高 | **生产推荐**，大规模 |
| Logstash JDBC | 低（分钟级） | 零侵入 | 低 | 对实时性要求不高 |

生产环境推荐 **Canal + MQ + ES**，零侵入业务代码，通过 MQ 解耦和削峰，消费端可独立扩展。

---

### Q7：ES 的 JVM 堆内存为什么不能超过 32GB？

**答**：JVM 在堆内存不超过特定阈值（通常 32GB 左右，受 JVM 版本和操作系统影响）时，会启用**压缩指针（Compressed OOPs）**技术，使用 4 字节指针代替 8 字节指针，节省约 30%~40% 的堆内存开销。一旦堆内存超过此阈值，指针膨胀为 8 字节，导致同样的数据结构占用更多内存，32GB 堆的实际可用空间可能不如 31GB。此外，ES 底层的 Lucene 依赖操作系统的文件系统缓存来加速索引文件读取，需要预留至少一半物理内存给操作系统。

---

### Q8：text 和 keyword 类型有什么区别？如何选择？

**答**：
- **text**：写入时会经过分词器处理，拆分为多个词项存入倒排索引。适用于全文搜索，不能直接用于排序和聚合
- **keyword**：不分词，整体作为一个词项存入倒排索引。适用于精确匹配、排序、聚合

选择原则：需要全文搜索用 text，需要精确匹配/排序/聚合用 keyword。大多数字符串字段建议使用 **multi-field** 同时定义两种类型，如 `"title": { "type": "text", "fields": { "keyword": { "type": "keyword" } } }`，全文搜索用 `title`，精确匹配和聚合用 `title.keyword`。
