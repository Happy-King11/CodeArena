USE codearena;
INSERT IGNORE INTO question (id,title,content,tags,judgeCase,judgeConfig,userId,difficulty) VALUES
(101,'两数之和','输入两个整数，输出它们的和。','["数学"]','[{"input":"1 2","output":"3"},{"input":"5 6","output":"11"}]','{"timeLimit":2000,"memoryLimit":262144}',0,1),
(102,'反转字符串','输入一个字符串，输出反转后的字符串。','["字符串"]','[{"input":"abc","output":"cba"}]','{"timeLimit":2000,"memoryLimit":262144}',0,2);
INSERT IGNORE INTO daily_question (dayDate,questionId) VALUES(CURDATE(),101);
INSERT IGNORE INTO mall_category(id,name) VALUES(1,'虚拟奖品'),(2,'周边');
INSERT IGNORE INTO mall_product(id,categoryId,name,price,stock,physical) VALUES
(201,1,'算法勋章',5,200,0),(202,2,'CodeArena 笔记本',50,100,1);
-- 预留 100 件秒杀库存，活动由商城管理员预热后开放
INSERT IGNORE INTO mall_seckill(id,productId,price,stock,total,startAt,endAt)
VALUES(301,201,1,100,100,UNIX_TIMESTAMP()*1000,(UNIX_TIMESTAMP()+86400)*1000);
