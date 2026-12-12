package com.unihelper.app.ui.admin;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.unihelper.app.R;
import com.unihelper.app.data.model.ReportItem;
import java.util.ArrayList;
import java.util.List;

public class ReportsAdapter extends RecyclerView.Adapter<ReportsAdapter.VH> {

    public interface ReportListener {
        void onModerate(ReportItem item);
    }

    private final List<ReportItem> items = new ArrayList<>();
    private final ReportListener listener;

    public ReportsAdapter(ReportListener listener) {
        this.listener = listener;
    }

    public void setItems(List<ReportItem> list) {
        items.clear();
        items.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new VH(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_report, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        ReportItem r = items.get(position);
        h.tvTarget.setText("#" + r.id + " [" + r.status + "] " + r.targetSummary);
        h.tvDetails.setText("Причина: " + r.reason + "\nОт: " + r.reporterName + "\nКомментарий: " + r.comment);
        h.btnModerate.setOnClickListener(v -> listener.onModerate(r));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        TextView tvTarget, tvDetails;
        Button btnModerate;
        VH(@NonNull View v) {
            super(v);
            tvTarget = v.findViewById(R.id.tvReportTarget);
            tvDetails = v.findViewById(R.id.tvReportDetails);
            btnModerate = v.findViewById(R.id.btnModerateReport);
        }
    }
}