package com.cn.mvc.shopmvc.service.impl;
import com.cn.mvc.shopmvc.utils.RedisUtil;
import org.junit.Test;
import redis.clients.jedis.Jedis;
import redis.clients.jedis.JedisPool;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import static org.junit.Assert.*;

public class DashboardVisitorDateTest {
 @Test public void readsTodaysFieldsInsteadOfHistoricalDemoDate(){check(false);}
 @Test public void missingTodaysMetricsAreZeroAndAllThreeRemainPresent(){check(true);}
 private void check(boolean missing){
  String today=LocalDate.now(ZoneId.of("Asia/Shanghai")).format(DateTimeFormatter.BASIC_ISO_DATE);
  List<String> fields=new ArrayList<>();JedisPool previous=RedisUtil.jedisPool;
  RedisUtil.jedisPool=new JedisPool(){@Override public Jedis getResource(){return new Jedis(){
   @Override public String hget(String key,String field){fields.add(field);return today.equals(field)?(missing?null:"42"):"999";}
   @Override public void close(){}
  };}};
  try{List<Map<String,String>> result=new DashboardServiceImpl().dau();assertEquals(3,result.size());assertEquals(Arrays.asList(today,today,today),fields);for(Map<String,String> value:result)assertEquals(missing?"0":"42",value.get("value"));}
  finally{RedisUtil.jedisPool.close();RedisUtil.jedisPool=previous;}
 }
}
